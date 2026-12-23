package ar.orbita.widget;

import java.nio.file.*;

public class Comparar {
    public static void main(String[] a) throws Exception {
        int n = 0, mal = 0, tocan = 0;
        for (String l : Files.readAllLines(Paths.get(a[0]))) {
            String[] p = l.split("\\|", -1); Tarea t = new Tarea();
            t.dia = p[0]; t.hecha = p[1].isEmpty() ? null : p[1]; t.mes = Integer.parseInt(p[2]); t.hasta = p[4].isEmpty() ? null : p[4];
            if (!p[3].isEmpty()) for (String r : p[3].split(",")) t.repite.add(Integer.parseInt(r));
            if (!p[5].isEmpty()) for (String h : p[5].split(",")) { String[] kv = h.split("="); t.hechas.put(kv[0], kv[1].equals("true") ? kv[0] : kv[1]); }
            String o = t.seRepite() ? t.ocurrencia(p[6]) : null;
            boolean toca = t.toca(p[6], p[7]); n++; if (toca) tocan++;
            if (toca != Boolean.parseBoolean(p[8]) || t.estaHecha(p[6]) != Boolean.parseBoolean(p[9]) || !(o == null ? "" : o).equals(p[10])) { if (mal++ < 5) System.out.println("Distinto: " + l); }
        }
        System.out.println(n + " casos, " + tocan + " tocan, " + mal + " distintos");
        if (mal > 0 || n < 1000) System.exit(1);
    }
}
