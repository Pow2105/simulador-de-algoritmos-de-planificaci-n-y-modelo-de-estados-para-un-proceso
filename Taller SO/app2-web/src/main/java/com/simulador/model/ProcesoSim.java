package com.simulador.model;

public class ProcesoSim {
    private int catalogo;
    private String nombreCatalogo;
    private long pid;
    private String nombre;
    private String usuario;
    private String descripcion;
    private int prioridad;          // 0=Expulsivo, 1=No Expulsivo
    private int quantum;            // longitud descripción = caracteres a escribir
    private int ejecuciones;        // veces que usó la CPU
    private int tiempoLlegada;
    private String estado;          // LISTO, EJECUCION, TERMINADO
    private int caracteresEscritos; // cuántos chars ya copió al archivo
    private long th;                // tiempo quantum (ms) definido por usuario

    public ProcesoSim() {
        this.estado = "LISTO";
        this.ejecuciones = 0;
        this.caracteresEscritos = 0;
    }

    // ─── Lógica de simulación ─────────────────────────────────────────────────

    /** Devuelve true si el proceso terminó su actividad */
    public boolean haTerminado() {
        return caracteresEscritos >= quantum;
    }

    /** Ejecuta un quantum: escribe UN carácter (consume 1 ejecución de quantum) */
    public void ejecutarUnCaracter() {
        if (!haTerminado()) {
            caracteresEscritos++;
        }
    }

    /** Cuántos caracteres le faltan por escribir */
    public int getCaracteresPendientes() {
        return Math.max(0, quantum - caracteresEscritos);
    }

    /** Ráfaga = TH * quantum (total ms que necesita el proceso) */
    public long getRafaga() {
        return th * quantum;
    }

    /** TurnaRound = Tiempo Finalización - Tiempo Llegada */
    public long getTurnaRound() {
        long tf = getTiempoFinalizacion();
        return tf - tiempoLlegada;
    }

    /** Tiempo Finalización = Quantum * #Ejecuciones (según guía) */
    public long getTiempoFinalizacion() {
        return (long) quantum * ejecuciones;
    }

    /** Progreso de 0.0 a 1.0 */
    public double getProgreso() {
        if (quantum == 0) return 1.0;
        return Math.min(1.0, (double) caracteresEscritos / quantum);
    }

    // ─── Getters / Setters ────────────────────────────────────────────────────
    public int getCatalogo() { return catalogo; }
    public void setCatalogo(int catalogo) { this.catalogo = catalogo; }

    public String getNombreCatalogo() { return nombreCatalogo; }
    public void setNombreCatalogo(String nombreCatalogo) { this.nombreCatalogo = nombreCatalogo; }

    public long getPid() { return pid; }
    public void setPid(long pid) { this.pid = pid; }

    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }

    public String getUsuario() { return usuario; }
    public void setUsuario(String usuario) { this.usuario = usuario; }

    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) { this.descripcion = descripcion; }

    public int getPrioridad() { return prioridad; }
    public void setPrioridad(int prioridad) { this.prioridad = prioridad; }

    public int getQuantum() { return quantum; }
    public void setQuantum(int quantum) { this.quantum = quantum; }

    public int getEjecuciones() { return ejecuciones; }
    public void setEjecuciones(int ejecuciones) { this.ejecuciones = ejecuciones; }

    public int getTiempoLlegada() { return tiempoLlegada; }
    public void setTiempoLlegada(int tiempoLlegada) { this.tiempoLlegada = tiempoLlegada; }

    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }

    public int getCaracteresEscritos() { return caracteresEscritos; }
    public void setCaracteresEscritos(int caracteresEscritos) { this.caracteresEscritos = caracteresEscritos; }

    public long getTh() { return th; }
    public void setTh(long th) { this.th = th; }

    public String getPrioridadTexto() { return prioridad == 0 ? "Expulsivo" : "No Expulsivo"; }
}