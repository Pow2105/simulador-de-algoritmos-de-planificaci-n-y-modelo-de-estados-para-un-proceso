package com.simulador.scheduler;

import com.simulador.model.ProcesoSim;

import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;

/**
 * Implementa Round Robin con modelo de estados:
 *   LISTO → EJECUCION → TERMINADO  (o  EJECUCION → LISTO si expulsivo)
 *
 * Cada proceso tiene su propio Thread. El scheduler controla quién ejecuta
 * usando semáforos. TH es el tiempo (ms) que consume cada carácter (quantum unit).
 */
public class RoundRobinScheduler {

    // ─── Estado global del scheduler ─────────────────────────────────────────
    private final Queue<ProcesoSim> colaListo      = new LinkedList<>();
    private ProcesoSim              enEjecucion     = null;
    private final List<ProcesoSim>  terminados      = new ArrayList<>();
    private final List<ProcesoSim>  todosProcesos   = new ArrayList<>();

    private volatile boolean corriendo  = false;
    private volatile boolean pausado    = false;
    private long th = 500; // ms por defecto

    // Semáforo: solo 1 proceso puede ejecutar a la vez
    private final Semaphore cpuSemaforo = new Semaphore(1);
    // Lock para estructuras compartidas
    private final Object lock = new Object();

    // Threads de cada proceso
    private final Map<Integer, Thread> threadsProcesos = new HashMap<>();
    // Thread principal del scheduler
    private Thread threadScheduler;

    // Callback para notificar cambios de estado a la UI (SSE)
    private Consumer<String> onCambioEstado;

    public void setOnCambioEstado(Consumer<String> cb) { this.onCambioEstado = cb; }

    // ─── API pública ──────────────────────────────────────────────────────────

    public void cargarProcesos(List<ProcesoSim> procesos, long th) {
        synchronized (lock) {
            this.th = th;
            colaListo.clear();
            terminados.clear();
            todosProcesos.clear();
            threadsProcesos.clear();
            enEjecucion = null;

            for (ProcesoSim p : procesos) {
                p.setTh(th);
                p.setEstado("LISTO");
                p.setCaracteresEscritos(0);
                p.setEjecuciones(0);
                colaListo.add(p);
                todosProcesos.add(p);
            }
        }
        notificarCambio("CARGADO");
    }

    public void iniciar() {
        if (corriendo) return;
        corriendo = true;
        pausado = false;

        // Lanzar thread de cada proceso
        synchronized (lock) {
            for (ProcesoSim p : todosProcesos) {
                Thread t = new Thread(() -> ejecutarProceso(p), "Proceso-" + p.getNombre());
                t.setDaemon(true);
                threadsProcesos.put(p.getCatalogo(), t);
            }
        }

        // Thread principal: orquesta el Round Robin
        threadScheduler = new Thread(this::bucleScheduler, "RR-Scheduler");
        threadScheduler.setDaemon(true);
        threadScheduler.start();
    }

    public void pausar() {
        pausado = true;
        notificarCambio("PAUSADO");
    }

    public void reanudar() {
        pausado = false;
        synchronized (lock) { lock.notifyAll(); }
        notificarCambio("REANUDADO");
    }

    public void reiniciar(List<ProcesoSim> procesos, long th) {
        detener();
        cargarProcesos(procesos, th);
        iniciar();
    }

    public void detener() {
        corriendo = false;
        pausado = false;
        if (threadScheduler != null) threadScheduler.interrupt();
        threadsProcesos.values().forEach(Thread::interrupt);
        cpuSemaforo.release(100); // desbloquear todo
        notificarCambio("DETENIDO");
    }

    // ─── Bucle principal Round Robin ──────────────────────────────────────────
    private void bucleScheduler() {
        // Lanzar todos los threads de procesos
        synchronized (lock) {
            threadsProcesos.values().forEach(Thread::start);
        }

        while (corriendo) {
            try {
                // Esperar si está pausado
                while (pausado) {
                    synchronized (lock) { lock.wait(200); }
                }

                ProcesoSim siguiente;
                synchronized (lock) {
                    if (colaListo.isEmpty() && enEjecucion == null) {
                        // Todo terminado
                        if (!terminados.isEmpty() && terminados.size() == todosProcesos.size()) {
                            corriendo = false;
                            notificarCambio("COMPLETADO");
                            break;
                        }
                        Thread.sleep(100);
                        continue;
                    }

                    // REGLA: Listo → Ejecución si no hay proceso en CPU
                    if (enEjecucion == null && !colaListo.isEmpty()) {
                        siguiente = colaListo.poll();
                        siguiente.setEstado("EJECUCION");
                        enEjecucion = siguiente;
                        siguiente.setEjecuciones(siguiente.getEjecuciones() + 1);
                        notificarCambio("ESTADO_CAMBIO");
                        // Permitir que el thread del proceso ejecute
                        cpuSemaforo.release();
                    }
                }
                Thread.sleep(50);

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
    }

    // ─── Thread de cada proceso ───────────────────────────────────────────────
    private void ejecutarProceso(ProcesoSim p) {
        while (corriendo && !p.haTerminado()) {
            try {
                // Esperar turno en la CPU
                cpuSemaforo.acquire();
                if (!corriendo) { cpuSemaforo.release(); break; }

                // Verificar que soy yo el que está en ejecución
                synchronized (lock) {
                    if (enEjecucion != p) {
                        cpuSemaforo.release();
                        Thread.sleep(50);
                        continue;
                    }
                }

                // Ejecutar caracteres mientras:
                //  - No haya terminado
                //  - Si es expulsivo (0): solo ejecuta 1 quantum completo y regresa
                //  - Si es no expulsivo (1): ejecuta hasta terminar

                boolean esExpulsivo = p.getPrioridad() == 0;

                if (esExpulsivo) {
                    // Expulsivo: ejecuta 1 quantum (caracteres que queden vs un límite fijo de 1)
                    // La guía dice: "si es expulsivo" -> liberar CPU
                    // Interpretamos: ejecuta un bloque y regresa a LISTO
                    while (!p.haTerminado() && corriendo && !pausado) {
                        p.ejecutarUnCaracter();
                        notificarCambio("PROGRESO");
                        Thread.sleep(th);
                        // Liberar CPU (expulsivo = Round Robin clásico)
                        break;
                    }
                } else {
                    // No expulsivo: ejecuta hasta terminar completo
                    while (!p.haTerminado() && corriendo && !pausado) {
                        p.ejecutarUnCaracter();
                        notificarCambio("PROGRESO");
                        Thread.sleep(th);
                    }
                }

                // Decidir transición de estado
                synchronized (lock) {
                    if (p.haTerminado()) {
                        // EJECUCION → TERMINADO
                        p.setEstado("TERMINADO");
                        terminados.add(p);
                        enEjecucion = null;
                    } else if (esExpulsivo) {
                        // EJECUCION → LISTO (solo si expulsivo)
                        p.setEstado("LISTO");
                        colaListo.add(p); // vuelve al final de la cola
                        enEjecucion = null;
                    }
                    notificarCambio("ESTADO_CAMBIO");
                }

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
    }

    // ─── Getters de estado ────────────────────────────────────────────────────
    public List<ProcesoSim> getColaListo() {
        synchronized (lock) { return new ArrayList<>(colaListo); }
    }

    public ProcesoSim getEnEjecucion() {
        synchronized (lock) { return enEjecucion; }
    }

    public List<ProcesoSim> getTerminados() {
        synchronized (lock) { return new ArrayList<>(terminados); }
    }

    public List<ProcesoSim> getTodos() {
        synchronized (lock) { return new ArrayList<>(todosProcesos); }
    }

    public boolean isCorriendo() { return corriendo; }
    public boolean isPausado() { return pausado; }
    public long getTh() { return th; }

    private void notificarCambio(String evento) {
        if (onCambioEstado != null) {
            try { onCambioEstado.accept(evento); } catch (Exception ignored) {}
        }
    }
}