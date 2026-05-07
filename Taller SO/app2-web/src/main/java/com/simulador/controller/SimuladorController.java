package com.simulador.controller;

import com.simulador.model.ProcesoSim;
import com.simulador.service.SimuladorService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@RestController
@RequestMapping("/api")
@CrossOrigin(origins = "*")
public class SimuladorController {

    @Autowired
    private SimuladorService simuladorService;

    private final ExecutorService sseExecutor = Executors.newCachedThreadPool();

    // ─── SSE: stream de eventos en tiempo real ────────────────────────────────
    @GetMapping(value = "/eventos", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamEventos() {
        SseEmitter emitter = new SseEmitter(Long.MAX_VALUE);
        SimuladorService.SseEmitter wrapper = data -> {
            try {
                emitter.send(SseEmitter.event().data(data));
            } catch (Exception e) {
                simuladorService.removeEmitter(wrapper2Ref[0]);
            }
        };
        // Guardar referencia para poder remover
        final SimuladorService.SseEmitter[] wrapper2Ref = {wrapper};
        simuladorService.addEmitter(wrapper);
        emitter.onCompletion(() -> simuladorService.removeEmitter(wrapper));
        emitter.onTimeout(() -> simuladorService.removeEmitter(wrapper));

        // Enviar estado inicial
        sseExecutor.execute(() -> {
            try {
                emitter.send(SseEmitter.event().data("CONECTADO"));
            } catch (Exception ignored) {}
        });
        return emitter;
    }

    // ─── Estado del simulador (polling) ───────────────────────────────────────
    @GetMapping("/estado")
    public ResponseEntity<Map<String, Object>> getEstado() {
        return ResponseEntity.ok(simuladorService.getEstadoActual());
    }

    // ─── Importar procesos desde App 1 ────────────────────────────────────────
    @PostMapping("/importar")
    public ResponseEntity<?> importarProcesos(@RequestBody Map<String, Object> body) {
        try {
            int cantidad = (int) body.getOrDefault("cantidad", 5);
            String orden = (String) body.getOrDefault("orden", "cpu");
            String urlApp1 = (String) body.getOrDefault("urlApp1", "http://localhost:8085");
            simuladorService.setUrlApp1(urlApp1);
            List<ProcesoSim> procesos = simuladorService.importarDesdeApp1(cantidad, orden);
            return ResponseEntity.ok(Map.of("ok", true, "cantidad", procesos.size(),
                    "procesos", convertirProcesos(procesos)));
        } catch (Exception e) {
            return ResponseEntity.status(503)
                    .body(Map.of("ok", false, "error", "No se pudo conectar con App 1: " + e.getMessage()));
        }
    }

    // ─── Iniciar simulación ───────────────────────────────────────────────────
    @PostMapping("/iniciar")
    public ResponseEntity<?> iniciarSimulacion(@RequestBody Map<String, Object> body) {
        try {
            long th = Long.parseLong(body.getOrDefault("th", 500).toString());
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> rawProcesos = (List<Map<String, Object>>) body.get("procesos");

            List<ProcesoSim> procesos = new ArrayList<>();
            for (Map<String, Object> raw : rawProcesos) {
                ProcesoSim p = new ProcesoSim();
                p.setCatalogo((int) raw.getOrDefault("catalogo", 0));
                p.setNombreCatalogo((String) raw.getOrDefault("nombreCatalogo", ""));
                p.setPid(Long.parseLong(raw.getOrDefault("pid", 0).toString()));
                p.setNombre((String) raw.getOrDefault("nombre", "P" + p.getCatalogo()));
                p.setUsuario((String) raw.getOrDefault("usuario", ""));
                p.setDescripcion((String) raw.getOrDefault("descripcion", ""));
                p.setPrioridad((int) raw.getOrDefault("prioridad", 0));
                String desc = p.getDescripcion();
                p.setQuantum(desc != null ? desc.length() : 0);
                p.setTiempoLlegada((int) raw.getOrDefault("tiempoLlegada", 0));
                procesos.add(p);
            }

            simuladorService.iniciarSimulacion(procesos, th);
            return ResponseEntity.ok(Map.of("ok", true, "mensaje", "Simulación iniciada con " + procesos.size() + " procesos"));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("ok", false, "error", e.getMessage()));
        }
    }

    @PostMapping("/pausar")
    public ResponseEntity<?> pausar() {
        simuladorService.pausar();
        return ResponseEntity.ok(Map.of("ok", true, "estado", "PAUSADO"));
    }

    @PostMapping("/reanudar")
    public ResponseEntity<?> reanudar() {
        simuladorService.reanudar();
        return ResponseEntity.ok(Map.of("ok", true, "estado", "REANUDADO"));
    }

    @PostMapping("/detener")
    public ResponseEntity<?> detener() {
        simuladorService.detener();
        return ResponseEntity.ok(Map.of("ok", true, "estado", "DETENIDO"));
    }

    @PostMapping("/reiniciar")
    public ResponseEntity<?> reiniciar(@RequestBody Map<String, Object> body) {
        long th = Long.parseLong(body.getOrDefault("th", 500).toString());
        simuladorService.reiniciar(th);
        return ResponseEntity.ok(Map.of("ok", true, "estado", "REINICIADO"));
    }

    // ─── Reporte ──────────────────────────────────────────────────────────────
    @GetMapping("/reporte")
    public ResponseEntity<List<Map<String, Object>>> getReporte() {
        return ResponseEntity.ok(simuladorService.getReporte());
    }

    // ─── Helper ───────────────────────────────────────────────────────────────
    private List<Map<String, Object>> convertirProcesos(List<ProcesoSim> procesos) {
        List<Map<String, Object>> lista = new ArrayList<>();
        for (ProcesoSim p : procesos) {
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
            m.put("tiempoLlegada", p.getTiempoLlegada());
            m.put("rafaga", p.getRafaga());
            lista.add(m);
        }
        return lista;
    }

    // Fix compilación: wrapper2Ref usada en lambda
    private final SimuladorService.SseEmitter[] wrapper2Ref = new SimuladorService.SseEmitter[1];
}