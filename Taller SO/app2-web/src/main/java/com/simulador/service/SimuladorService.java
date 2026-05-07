package com.simulador.service;

import com.simulador.model.ProcesoSim;
import com.simulador.scheduler.RoundRobinScheduler;

import org.springframework.stereotype.Service;
import org.w3c.dom.*;

import javax.xml.parsers.*;
import java.io.*;
import java.net.*;
import java.util.*;

@Service
public class SimuladorService {

    private final RoundRobinScheduler scheduler = new RoundRobinScheduler();
    private List<ProcesoSim> procesosActuales = new ArrayList<>();
    private String urlApp1 = "http://localhost:8085";
    private long th = 500; // ms

    // SSE listeners
    private final List<SseEmitter> emitters = Collections.synchronizedList(new ArrayList<>());

    public SimuladorService() {
        scheduler.setOnCambioEstado(evento -> broadcastSse(evento));
    }

    // ─── Importar desde App 1 ─────────────────────────────────────────────────
    public List<ProcesoSim> importarDesdeApp1(int cantidad, String orden) throws Exception {
        String url = urlApp1 + "/api/procesos?cantidad=" + cantidad + "&orden=" + orden;
        return parsearXML(fetchXML(url));
    }

    public List<ProcesoSim> importarDesdeApp1ConCatalogo(int catalogo, String nomCat, int cantidad, String orden) throws Exception {
        String url = urlApp1 + "/api/procesos?cantidad=" + cantidad + "&orden=" + orden
                + "&catalogo=" + catalogo + "&nombreCatalogo=" + URLEncoder.encode(nomCat, "UTF-8");
        return parsearXML(fetchXML(url));
    }

    private String fetchXML(String urlStr) throws Exception {
        URL url = new URL(urlStr);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setConnectTimeout(3000);
        conn.setReadTimeout(5000);
        conn.setRequestMethod("GET");
        try (BufferedReader br = new BufferedReader(
                new InputStreamReader(conn.getInputStream(), "UTF-8"))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) sb.append(line).append('\n');
            return sb.toString();
        }
    }

    private List<ProcesoSim> parsearXML(String xml) throws Exception {
        List<ProcesoSim> lista = new ArrayList<>();
        DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
        DocumentBuilder db = dbf.newDocumentBuilder();
        Document doc = db.parse(new ByteArrayInputStream(xml.getBytes("UTF-8")));
        doc.getDocumentElement().normalize();

        NodeList procNodes = doc.getElementsByTagName("proceso");
        for (int i = 0; i < procNodes.getLength(); i++) {
            Element el = (Element) procNodes.item(i);
            ProcesoSim p = new ProcesoSim();
            p.setCatalogo(getInt(el, "catalogo", i + 1));
            p.setNombreCatalogo(getText(el, "nombreCatalogo"));
            p.setPid(getLong(el, "pid", 0));
            p.setNombre(getText(el, "nombre"));
            p.setUsuario(getText(el, "usuario"));
            p.setDescripcion(getText(el, "descripcion"));
            p.setPrioridad(getInt(el, "prioridad", 0));
            p.setQuantum(getInt(el, "quantum", p.getDescripcion().length()));
            p.setTiempoLlegada(getInt(el, "tiempoLlegada", i));
            p.setTh(th);
            lista.add(p);
        }
        return lista;
    }

    // ─── Control del simulador ────────────────────────────────────────────────
    public void iniciarSimulacion(List<ProcesoSim> procesos, long thMs) {
        this.th = thMs;
        this.procesosActuales = procesos;
        scheduler.cargarProcesos(procesos, thMs);
        scheduler.iniciar();
    }

    public void pausar() { scheduler.pausar(); }
    public void reanudar() { scheduler.reanudar(); }
    public void detener() { scheduler.detener(); }
    public void reiniciar(long thMs) {
        List<ProcesoSim> copia = crearCopiaFresca(procesosActuales);
        this.th = thMs;
        scheduler.reiniciar(copia, thMs);
    }

    private List<ProcesoSim> crearCopiaFresca(List<ProcesoSim> originales) {
        List<ProcesoSim> copia = new ArrayList<>();
        for (ProcesoSim orig : originales) {
            ProcesoSim p = new ProcesoSim();
            p.setCatalogo(orig.getCatalogo());
            p.setNombreCatalogo(orig.getNombreCatalogo());
            p.setPid(orig.getPid());
            p.setNombre(orig.getNombre());
            p.setUsuario(orig.getUsuario());
            p.setDescripcion(orig.getDescripcion());
            p.setPrioridad(orig.getPrioridad());
            p.setQuantum(orig.getQuantum());
            p.setTiempoLlegada(orig.getTiempoLlegada());
            copia.add(p);
        }
        return copia;
    }

    // ─── Estado actual para la UI ─────────────────────────────────────────────
    public Map<String, Object> getEstadoActual() {
        Map<String, Object> estado = new LinkedHashMap<>();
        estado.put("corriendo", scheduler.isCorriendo());
        estado.put("pausado", scheduler.isPausado());
        estado.put("th", scheduler.getTh());
        estado.put("listos", toMapList(scheduler.getColaListo()));
        ProcesoSim exec = scheduler.getEnEjecucion();
        estado.put("enEjecucion", exec != null ? toMap(exec) : null);
        estado.put("terminados", toMapList(scheduler.getTerminados()));
        return estado;
    }

    public List<Map<String, Object>> getReporte() {
        List<Map<String, Object>> reporte = new ArrayList<>();
        for (ProcesoSim p : scheduler.getTodos()) {
            Map<String, Object> fila = new LinkedHashMap<>();
            fila.put("nombre", p.getNombre());
            fila.put("tiempoLlegada", p.getTiempoLlegada());
            fila.put("rafaga", p.getRafaga());
            fila.put("prioridad", p.getPrioridad());
            fila.put("prioridadTexto", p.getPrioridadTexto());
            fila.put("turnaRound", p.getTurnaRound());
            fila.put("tiempoFinalizacion", p.getTiempoFinalizacion());
            fila.put("ejecuciones", p.getEjecuciones());
            fila.put("estado", p.getEstado());
            reporte.add(fila);
        }
        return reporte;
    }

    // ─── SSE ──────────────────────────────────────────────────────────────────
    public void addEmitter(SseEmitter emitter) { emitters.add(emitter); }
    public void removeEmitter(SseEmitter emitter) { emitters.remove(emitter); }

    private void broadcastSse(String evento) {
        synchronized (emitters) {
            Iterator<SseEmitter> it = emitters.iterator();
            while (it.hasNext()) {
                SseEmitter e = it.next();
                try { e.send(evento); } catch (Exception ex) { it.remove(); }
            }
        }
    }

    // ─── Setters externos ─────────────────────────────────────────────────────
    public void setUrlApp1(String url) { this.urlApp1 = url; }
    public void setTh(long th) { this.th = th; }
    public long getTh() { return th; }

    // ─── Helpers ──────────────────────────────────────────────────────────────
    private List<Map<String, Object>> toMapList(List<ProcesoSim> lista) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (ProcesoSim p : lista) result.add(toMap(p));
        return result;
    }

    private Map<String, Object> toMap(ProcesoSim p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("catalogo", p.getCatalogo());
        m.put("nombreCatalogo", p.getNombreCatalogo());
        m.put("pid", p.getPid());
        m.put("nombre", p.getNombre());
        m.put("usuario", p.getUsuario());
        m.put("descripcion", p.getDescripcion());
        m.put("prioridad", p.getPrioridad());
        m.put("prioridadTexto", p.getPrioridadTexto());
        m.put("quantum", p.getQuantum());
        m.put("ejecuciones", p.getEjecuciones());
        m.put("tiempoLlegada", p.getTiempoLlegada());
        m.put("estado", p.getEstado());
        m.put("caracteresEscritos", p.getCaracteresEscritos());
        m.put("progreso", p.getProgreso());
        m.put("rafaga", p.getRafaga());
        m.put("tiempoFinalizacion", p.getTiempoFinalizacion());
        m.put("turnaRound", p.getTurnaRound());
        return m;
    }

    private String getText(Element el, String tag) {
        NodeList nl = el.getElementsByTagName(tag);
        return nl.getLength() > 0 ? nl.item(0).getTextContent().trim() : "";
    }

    private int getInt(Element el, String tag, int def) {
        try { return Integer.parseInt(getText(el, tag)); } catch (Exception e) { return def; }
    }

    private long getLong(Element el, String tag, long def) {
        try { return Long.parseLong(getText(el, tag)); } catch (Exception e) { return def; }
    }

    // SSE emitter stub (reemplazado por Spring's SseEmitter en el controller)
    public interface SseEmitter {
        void send(String data) throws Exception;
    }
}