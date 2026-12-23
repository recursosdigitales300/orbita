package ar.orbita.widget;

import android.content.Context;
import android.content.SharedPreferences;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Lo que la app guarda en el celu: la sesión, la última copia de los pendientes y las marcas sin enviar. */
class Datos {
    private static final Object LLAVE = new Object();

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("orbita", Context.MODE_PRIVATE); }
    static boolean conSesion(Context c) { return prefs(c).getString("refresh", null) != null; }
    static String hoy() { return LocalDate.now().toString(); }

    private static JSONArray lista(Context c, String clave) {
        try { return new JSONArray(prefs(c).getString(clave, "[]")); } catch (JSONException e) { return new JSONArray(); }
    }
    private static String texto(JSONObject o, String k) { return o.isNull(k) ? null : o.optString(k, null); }

    private static Tarea leer(JSONObject o) {
        Tarea t = new Tarea();
        t.id = texto(o, "id"); t.texto = texto(o, "texto"); t.dia = texto(o, "dia");
        t.hecha = texto(o, "hecha"); t.hasta = texto(o, "hasta"); t.mes = o.optInt("mes", 0);
        JSONArray r = o.optJSONArray("repite");
        for (int i = 0; r != null && i < r.length(); i++) t.repite.add(r.optInt(i));
        JSONObject h = o.optJSONObject("hechas");
        if (h != null) for (Iterator<String> it = h.keys(); it.hasNext(); ) {
            String k = it.next(), v = h.optString(k);
            t.hechas.put(k, "true".equals(v) ? k : v);
        }
        return t;
    }

    private static void aplicar(List<Tarea> tareas, JSONArray marcas) {
        for (int i = 0; i < marcas.length(); i++) {
            JSONObject m = marcas.optJSONObject(i);
            for (Tarea t : tareas) if (t.id.equals(m.optString("tarea"))) t.marcar(m.optString("clave"), m.optBoolean("hecha"), m.optString("dia"));
        }
    }

    /** Los pendientes de hoy en el orden de Órbita, con los hechos al final. */
    static List<Tarea> deHoy(Context c) {
        List<Tarea> todas = new ArrayList<>(), sin = new ArrayList<>(), hechas = new ArrayList<>();
        synchronized (LLAVE) {
            JSONArray a = lista(c, "tareas");
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.optJSONObject(i);
                Tarea t = o == null ? null : leer(o);
                if (t != null && t.id != null && t.texto != null && t.dia != null) todas.add(t);
            }
            aplicar(todas, lista(c, "marcasNube"));
            aplicar(todas, lista(c, "marcas"));
        }
        String k = hoy();
        for (Tarea t : todas) if (t.toca(k, k)) (t.estaHecha(k) ? hechas : sin).add(t);
        sin.addAll(hechas);
        return sin;
    }

    static void tocar(Context c, String id) {
        String k = hoy();
        for (Tarea t : deHoy(c)) if (t.id.equals(id)) {
            try {
                JSONObject m = new JSONObject().put("u", UUID.randomUUID().toString()).put("tarea", id)
                    .put("clave", t.clave(k)).put("hecha", !t.estaHecha(k)).put("dia", k);
                synchronized (LLAVE) { prefs(c).edit().putString("marcas", lista(c, "marcas").put(m).toString()).commit(); }
            } catch (JSONException e) { throw new IllegalStateException(e); }
            return;
        }
    }

    static JSONArray sinEnviar(Context c) { synchronized (LLAVE) { return lista(c, "marcas"); } }

    /** Saca las que ya llegaron a la nube; lo que se marcó mientras tanto queda. */
    static void enviadas(Context c, JSONArray listas, JSONArray enLaNube) {
        synchronized (LLAVE) {
            JSONArray quedan = new JSONArray(), hay = lista(c, "marcas");
            for (int i = 0; i < hay.length(); i++) {
                boolean ya = false;
                for (int j = 0; j < listas.length(); j++) ya |= listas.optJSONObject(j).optString("u").equals(hay.optJSONObject(i).optString("u"));
                if (!ya) quedan.put(hay.optJSONObject(i));
            }
            JSONArray nube = lista(c, "marcasNube");
            for (int i = 0; i < enLaNube.length(); i++) nube.put(enLaNube.optJSONObject(i));
            prefs(c).edit().putString("marcas", quedan.toString()).putString("marcasNube", nube.toString()).commit();
        }
    }

    static void recibidas(Context c, String tareas, String marcas) {
        synchronized (LLAVE) {
            prefs(c).edit().putString("tareas", tareas).putString("marcasNube", marcas).putLong("ultima", System.currentTimeMillis()).commit();
        }
    }
}
