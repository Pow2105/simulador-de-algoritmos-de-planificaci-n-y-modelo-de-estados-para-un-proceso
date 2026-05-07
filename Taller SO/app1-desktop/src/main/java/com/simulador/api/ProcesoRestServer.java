package com.simulador.api;

import com.simulador.model.Proceso;
import com.simulador.service.ProcesoService;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import java.io.*;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Servidor HTTP embebido que expone los procesos en formato XML (REST).
 * Endpoints:
 *   GET /api/procesos?cantidad=5&orden=cpu&catalogo=1&nombreCatalogo=MiCat
 *   GET /api/procesos/algoritmo
 */
public class ProcesoRestServer {

    private final ProcesoService service = new ProcesoService();
    private HttpServer server;
    private List<Proceso> catalogoActual = new ArrayList<>();
    private String nombreCatalogo = "";
    private int numeroCatalogo = 1;

    public void iniciar(int puerto) throws IOException {
        server = HttpServer.create(new InetSocketAddress(puerto), 0);
        server.createContext("/api/procesos", new ProcesosHandler());
        server.createContext("/api/procesos/algoritmo", new AlgoritmoHandler());
        server.setExecutor(null);
        server.start();
        System.out.println("REST Server iniciado en puerto " + puerto);
    }

    public void detener() {
        if (server != null) server.stop(0);
    }

    public void actualizarCatalogo(List<Proceso> procesos, int catalogo, String nombre) {
        this.catalogoActual = procesos;
        this.numeroCatalogo = catalogo;
        this.nombreCatalogo = nombre;
    }

    // ─── Handler: lista de procesos ───────────────────────────────────────────
    class ProcesosHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            // CORS
            exchange.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
            exchange.getResponseHeaders().add("Content-Type", "application/xml; charset=utf-8");

            if ("OPTIONS".equals(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(204, -1);
                return;
            }

            Map<String, String> params = parseQuery(exchange.getRequestURI().getQuery());
            int cantidad = Integer.parseInt(params.getOrDefault("cantidad", "5"));
            String orden = params.getOrDefault("orden", "cpu");
            int cat = Integer.parseInt(params.getOrDefault("catalogo", String.valueOf(numeroCatalogo)));
            String nomCat = params.getOrDefault("nombreCatalogo", nombreCatalogo);

            List<Proceso> procesos;
            if (!catalogoActual.isEmpty()) {
                procesos = catalogoActual;
            } else {
                procesos = service.obtenerProcesosSO(cantidad, orden);
            }

            // Asignar catálogo y tiempos de llegada
            for (int i = 0; i < procesos.size(); i++) {
                Proceso p = procesos.get(i);
                if (p.getCatalogo() == 0) p.setCatalogo(cat * 100 + i + 1);
                if (p.getNombreCatalogo() == null || p.getNombreCatalogo().isEmpty())
                    p.setNombreCatalogo(nomCat);
                p.setTiempoLlegada(i == 0 ? 0 : procesos.get(i - 1).getTiempoLlegada() + 1);
            }

            String xml = buildProcesosXML(procesos, nomCat, cat);
            byte[] bytes = xml.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) { os.write(bytes); }
        }
    }

    // ─── Handler: datos del algoritmo de planificación ───────────────────────
    class AlgoritmoHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            exchange.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
            exchange.getResponseHeaders().add("Content-Type", "application/xml; charset=utf-8");

            String xml = buildAlgoritmoXML();
            byte[] bytes = xml.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) { os.write(bytes); }
        }
    }

    // ─── Builders XML ────────────────────────────────────────────────────────
    private String buildProcesosXML(List<Proceso> procesos, String nomCat, int cat) {
        StringBuilder sb = new StringBuilder();
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        sb.append("<catalogo>\n");
        sb.append("  <numero>").append(cat).append("</numero>\n");
        sb.append("  <nombre>").append(escXml(nomCat)).append("</nombre>\n");
        sb.append("  <totalProcesos>").append(procesos.size()).append("</totalProcesos>\n");
        sb.append("  <procesos>\n");
        for (Proceso p : procesos) {
            sb.append("    <proceso>\n");
            sb.append("      <catalogo>").append(p.getCatalogo()).append("</catalogo>\n");
            sb.append("      <nombreCatalogo>").append(escXml(p.getNombreCatalogo())).append("</nombreCatalogo>\n");
            sb.append("      <pid>").append(p.getPid()).append("</pid>\n");
            sb.append("      <nombre>").append(escXml(p.getNombre())).append("</nombre>\n");
            sb.append("      <usuario>").append(escXml(p.getUsuario())).append("</usuario>\n");
            sb.append("      <descripcion>").append(escXml(p.getDescripcion())).append("</descripcion>\n");
            sb.append("      <prioridad>").append(p.getPrioridad()).append("</prioridad>\n");
            sb.append("      <prioridadTexto>").append(p.getPrioridadTexto()).append("</prioridadTexto>\n");
            sb.append("      <cpuUso>").append(p.getCpuUso()).append("</cpuUso>\n");
            sb.append("      <memoriaUso>").append(p.getMemoriaUso()).append("</memoriaUso>\n");
            sb.append("      <quantum>").append(p.getQuantum()).append("</quantum>\n");
            sb.append("      <tiempoLlegada>").append(p.getTiempoLlegada()).append("</tiempoLlegada>\n");
            sb.append("    </proceso>\n");
        }
        sb.append("  </procesos>\n");
        sb.append("</catalogo>");
        return sb.toString();
    }

    private String buildAlgoritmoXML() {
        StringBuilder sb = new StringBuilder();
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        sb.append("<algoritmo>\n");
        sb.append("  <tipo>ROUND_ROBIN</tipo>\n");
        sb.append("  <descripcion>Algoritmo de planificacion Round Robin con expulsion</descripcion>\n");
        sb.append("  <unidadTiempo>milisegundos</unidadTiempo>\n");
        sb.append("  <estados>\n");
        sb.append("    <estado>LISTO</estado>\n");
        sb.append("    <estado>EJECUCION</estado>\n");
        sb.append("    <estado>TERMINADO</estado>\n");
        sb.append("  </estados>\n");
        sb.append("  <reglasLiberacion>\n");
        sb.append("    <regla>Culminacion total de actividad</regla>\n");
        sb.append("    <regla>Proceso expulsivo (prioridad=0) agota quantum</regla>\n");
        sb.append("  </reglasLiberacion>\n");
        sb.append("</algoritmo>");
        return sb.toString();
    }

    // ─── Utilidades ──────────────────────────────────────────────────────────
    private Map<String, String> parseQuery(String query) {
        Map<String, String> map = new HashMap<>();
        if (query == null || query.isEmpty()) return map;
        for (String pair : query.split("&")) {
            String[] kv = pair.split("=", 2);
            if (kv.length == 2) {
                try {
                    map.put(URLDecoder.decode(kv[0], "UTF-8"),
                            URLDecoder.decode(kv[1], "UTF-8"));
                } catch (Exception ignored) {}
            }
        }
        return map;
    }

    private String escXml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&apos;");
    }
}