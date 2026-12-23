package ar.orbita.widget;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Un pendiente. Es la misma lógica de «pendientes» en index.html; pruebas/ verifica que den igual. */
class Tarea {
    String id, texto, dia, hecha, hasta;
    int mes;
    final Set<Integer> repite = new HashSet<>();            // 0 = domingo
    final Map<String, String> hechas = new HashMap<>();     // fecha que tocaba -> día en que la hizo

    boolean seRepite() { return mes > 0 || !repite.isEmpty(); }

    /** El último día que tocaba, hasta k. */
    String ocurrencia(String k) {
        LocalDate f = LocalDate.parse(k), o = null;
        if (mes > 0) {
            o = f.withDayOfMonth(Math.min(mes, f.lengthOfMonth()));
            if (o.isAfter(f)) {
                LocalDate a = f.withDayOfMonth(1).minusMonths(1);
                o = a.withDayOfMonth(Math.min(mes, a.lengthOfMonth()));
            }
        } else {
            for (int i = 0; i < 7 && o == null; i++) {
                LocalDate d = f.minusDays(i);
                if (repite.contains(d.getDayOfWeek().getValue() % 7)) o = d;
            }
        }
        return o != null && o.toString().compareTo(dia) >= 0 ? o.toString() : null;
    }

    boolean toca(String k, String hoy) {
        if (seRepite()) {
            if (k.compareTo(dia) < 0 || (hasta != null && k.compareTo(hasta) > 0)) return false;
            String o = ocurrencia(k);
            if (o == null) return false;
            String h = hechas.get(o);
            return h != null ? h.equals(k) : o.equals(k) || k.equals(hoy);
        }
        if (hecha != null) return hecha.equals(k);
        return dia.equals(k) || (k.equals(hoy) && dia.compareTo(k) < 0);
    }

    boolean estaHecha(String k) {
        if (!seRepite()) return k.equals(hecha);
        String o = ocurrencia(k);
        return o != null && k.equals(hechas.get(o));
    }

    /** El día al que corresponde lo que se marca hoy. */
    String clave(String k) { return seRepite() ? ocurrencia(k) : dia; }

    void marcar(String clave, boolean si, String cuando) {
        if (seRepite()) { if (si) hechas.put(clave, cuando); else hechas.remove(clave); }
        else hecha = si ? cuando : null;
    }
}
