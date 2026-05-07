package com.simulador.service;

import com.simulador.model.Proceso;

import java.io.*;
import java.util.*;

public class ProcesoService {

    /**
     * Obtiene los N procesos del sistema operativo.
     * @param cantidad número de procesos a obtener
     * @param ordenarPor "cpu" o "memoria"
     */
    public List<Proceso> obtenerProcesosSO(int cantidad, String ordenarPor) {
        List<Proceso> procesos = new ArrayList<>();
        String os = System.getProperty("os.name").toLowerCase();

        try {
            if (os.contains("linux") || os.contains("mac")) {
                procesos = obtenerProcesosUnix(cantidad, ordenarPor);
            } else if (os.contains("win")) {
                procesos = obtenerProcesosWindows(cantidad, ordenarPor);
            }
        } catch (Exception e) {
            // Fallback: procesos simulados si no hay permisos
            procesos = generarProcesosFallback(cantidad);
        }

        return procesos;
    }

    private List<Proceso> obtenerProcesosUnix(int cantidad, String ordenarPor) throws Exception {
        List<Proceso> procesos = new ArrayList<>();
        String sortFlag = ordenarPor.equalsIgnoreCase("cpu") ? "--sort=-%cpu" : "--sort=-%mem";
        // ps -eo pid,user,%cpu,%mem,comm con límite
        ProcessBuilder pb = new ProcessBuilder(
            "ps", "-eo", "pid,user,%cpu,%mem,comm", sortFlag
        );
        pb.redirectErrorStream(true);
        Process proc = pb.start();

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(proc.getInputStream()))) {
            String line;
            int count = 0;
            boolean firstLine = true;
            while ((line = reader.readLine()) != null && count < cantidad) {
                if (firstLine) { firstLine = false; continue; } // saltar header
                String[] parts = line.trim().split("\\s+");
                if (parts.length >= 5) {
                    try {
                        long pid = Long.parseLong(parts[0]);
                        String usuario = parts[1];
                        double cpu = Double.parseDouble(parts[2]);
                        double mem = Double.parseDouble(parts[3]);
                        String nombre = parts[4];
                        // Prioridad: procesos del sistema (root/daemon) = No Expulsivo (1)
                        int prioridad = (usuario.equals("root") || usuario.equals("daemon")
                                || usuario.equals("_") || usuario.equals("system")) ? 1 : 0;
                        String desc = generarDescripcion(nombre, usuario);
                        Proceso p = new Proceso(pid, nombre, usuario, desc, prioridad, cpu, mem);
                        procesos.add(p);
                        count++;
                    } catch (NumberFormatException ignored) {}
                }
            }
        }
        return procesos;
    }

    private List<Proceso> obtenerProcesosWindows(int cantidad, String ordenarPor) throws Exception {
        List<Proceso> procesos = new ArrayList<>();
        String sortBy = ordenarPor.equalsIgnoreCase("cpu") ? "WorkingSetSize" : "WorkingSetSize";
        ProcessBuilder pb = new ProcessBuilder(
            "tasklist", "/FO", "CSV", "/NH"
        );
        pb.redirectErrorStream(true);
        Process proc = pb.start();

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(proc.getInputStream()))) {
            String line;
            int count = 0;
            while ((line = reader.readLine()) != null && count < cantidad) {
                // Formato: "nombre","pid","session","#","memoria K"
                String[] parts = line.replace("\"", "").split(",");
                if (parts.length >= 5) {
                    try {
                        String nombre = parts[0];
                        long pid = Long.parseLong(parts[1].trim());
                        String usuario = "SYSTEM";
                        double mem = Double.parseDouble(parts[4].replace(" K", "").replace(",", "").trim()) / 1024.0;
                        int prioridad = nombre.toLowerCase().contains("system")
                                || nombre.toLowerCase().contains("svchost") ? 1 : 0;
                        String desc = generarDescripcion(nombre, usuario);
                        Proceso p = new Proceso(pid, nombre, usuario, desc, prioridad, 0.0, mem);
                        procesos.add(p);
                        count++;
                    } catch (NumberFormatException ignored) {}
                }
            }
        }
        return procesos;
    }

    private List<Proceso> generarProcesosFallback(int cantidad) {
        String[][] datos = {
            {"bash", "root", "Shell de inicio del sistema operativo Linux"},
            {"chrome", "usuario", "Navegador web Google Chrome en ejecucion"},
            {"java", "usuario", "Maquina virtual de Java JVM ejecutando aplicacion"},
            {"python3", "usuario", "Interprete de Python ejecutando script de datos"},
            {"nginx", "www-data", "Servidor web Nginx gestionando peticiones HTTP"},
            {"mysql", "mysql", "Sistema de gestion de base de datos MySQL"},
            {"sshd", "root", "Demonio SSH para conexiones remotas seguras"},
            {"cron", "root", "Planificador de tareas del sistema operativo"},
            {"docker", "root", "Motor de contenedores Docker en ejecucion"},
            {"vim", "usuario", "Editor de texto Vim con archivo abierto activo"}
        };

        List<Proceso> lista = new ArrayList<>();
        Random rnd = new Random();
        for (int i = 0; i < Math.min(cantidad, datos.length); i++) {
            String nombre = datos[i][0];
            String usuario = datos[i][1];
            String desc = datos[i][2];
            int prioridad = usuario.equals("root") || usuario.equals("www-data")
                    || usuario.equals("mysql") ? 1 : 0;
            double cpu = Math.round(rnd.nextDouble() * 30 * 10) / 10.0;
            double mem = Math.round(rnd.nextDouble() * 20 * 10) / 10.0;
            long pid = 1000 + rnd.nextInt(8000);
            lista.add(new Proceso(pid, nombre, usuario, desc, prioridad, cpu, mem));
        }
        return lista;
    }

    private String generarDescripcion(String nombre, String usuario) {
        return String.format("Proceso %s ejecutado por %s en el sistema operativo", nombre, usuario);
    }
}