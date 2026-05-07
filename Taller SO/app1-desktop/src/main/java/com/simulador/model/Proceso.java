package com.simulador.model;
 
public class Proceso {
    private int catalogo;
    private String nombreCatalogo;
    private long pid;
    private String nombre;
    private String usuario;
    private String descripcion;
    private int prioridad; // 0 = Expulsivo, 1 = No Expulsivo
    private double cpuUso;
    private double memoriaUso;
    // Campos calculados para el simulador
    private int quantum;        // longitud descripcion
    private int ejecuciones;    // veces que usó CPU
    private int tiempoLlegada;
    private String estado;      // LISTO, EJECUCION, TERMINADO
 
    public Proceso() {
        this.estado = "LISTO";
        this.ejecuciones = 0;
    }
 
    public Proceso(long pid, String nombre, String usuario, String descripcion, int prioridad,
                   double cpuUso, double memoriaUso) {
        this.pid = pid;
        this.nombre = nombre;
        this.usuario = usuario;
        this.descripcion = descripcion;
        this.prioridad = prioridad;
        this.cpuUso = cpuUso;
        this.memoriaUso = memoriaUso;
        this.quantum = descripcion != null ? descripcion.length() : 0;
        this.estado = "LISTO";
        this.ejecuciones = 0;
    }
 
    // Getters y Setters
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
    public void setDescripcion(String descripcion) {
        this.descripcion = descripcion;
        this.quantum = descripcion != null ? descripcion.length() : 0;
    }
 
    public int getPrioridad() { return prioridad; }
    public void setPrioridad(int prioridad) { this.prioridad = prioridad; }
 
    public double getCpuUso() { return cpuUso; }
    public void setCpuUso(double cpuUso) { this.cpuUso = cpuUso; }
 
    public double getMemoriaUso() { return memoriaUso; }
    public void setMemoriaUso(double memoriaUso) { this.memoriaUso = memoriaUso; }
 
    public int getQuantum() { return quantum; }
    public void setQuantum(int quantum) { this.quantum = quantum; }
 
    public int getEjecuciones() { return ejecuciones; }
    public void setEjecuciones(int ejecuciones) { this.ejecuciones = ejecuciones; }
 
    public int getTiempoLlegada() { return tiempoLlegada; }
    public void setTiempoLlegada(int tiempoLlegada) { this.tiempoLlegada = tiempoLlegada; }
 
    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }
 
    public String getPrioridadTexto() { return prioridad == 0 ? "Expulsivo" : "No Expulsivo"; }
 
    @Override
    public String toString() {
        return String.format("[%d] %s (PID:%d) - %s", catalogo, nombre, pid, getPrioridadTexto());
    }
}