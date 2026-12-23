package ar.orbita.widget;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Habla con Supabase. Lee solo los pendientes y anota las marcas en marcas_widget: nunca escribe en «datos». */
class Nube {
    static class Falla extends IOException {
        final int codigo;
        Falla(int codigo, String m) { super(m); this.codigo = codigo; }
    }

    private static String pedir(String metodo, String ruta, String token, String cuerpo) throws IOException {
        HttpURLConnection h = (HttpURLConnection) new URL(Config.URL + ruta).openConnection();
        try {
            h.setRequestMethod(metodo); h.setConnectTimeout(12000); h.setReadTimeout(15000); h.setUseCaches(false);
            h.setRequestProperty("apikey", Config.CLAVE);
            if (token != null) h.setRequestProperty("Authorization", "Bearer " + token);
            if (cuerpo != null) {
                h.setDoOutput(true); h.setRequestProperty("Content-Type", "application/json");
                h.setRequestProperty("Prefer", "return=representation");
                h.getOutputStream().write(cuerpo.getBytes(StandardCharsets.UTF_8));
            }
            int cod = h.getResponseCode();
            InputStream in = cod < 400 ? h.getInputStream() : h.getErrorStream();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            if (in != null) { byte[] b = new byte[8192]; for (int n; (n = in.read(b)) > 0; ) out.write(b, 0, n); }
            String r = new String(out.toByteArray(), StandardCharsets.UTF_8);
            if (cod >= 400) throw new Falla(cod, r);
            return r;
        } finally { h.disconnect(); }
    }

    private static String guardarSesion(Context c, String r) throws JSONException {
        JSONObject o = new JSONObject(r);
        String token = o.getString("access_token");
        SharedPreferences.Editor e = Datos.prefs(c).edit().putString("access", token).putString("refresh", o.getString("refresh_token"))
            .putLong("vence", System.currentTimeMillis() + o.getLong("expires_in") * 1000);
        if (o.has("user")) e.putString("uid", o.getJSONObject("user").getString("id"));
        e.commit();
        return token;
    }

    static synchronized void entrar(Context c, String mail, String pass) throws IOException, JSONException {
        guardarSesion(c, pedir("POST", "/auth/v1/token?grant_type=password", null, new JSONObject().put("email", mail).put("password", pass).toString()));
    }

    static synchronized void salir(Context c) {
        String t = Datos.prefs(c).getString("access", null);
        try { if (t != null) pedir("POST", "/auth/v1/logout?scope=local", t, "{}"); } catch (IOException e) { /* igual se borra del celu */ }
        SharedPreferences p = Datos.prefs(c);
        p.edit().remove("access").remove("refresh").remove("vence").remove("uid").remove("tareas").remove("marcas").remove("marcasNube").remove("ultima").commit();
    }

    private static String token(Context c) throws IOException, JSONException {
        SharedPreferences p = Datos.prefs(c);
        if (System.currentTimeMillis() < p.getLong("vence", 0) - 60000) return p.getString("access", null);
        try {
            return guardarSesion(c, pedir("POST", "/auth/v1/token?grant_type=refresh_token", null, new JSONObject().put("refresh_token", p.getString("refresh", "")).toString()));
        } catch (Falla f) {
            if (f.codigo == 400 || f.codigo == 401 || f.codigo == 403) p.edit().remove("refresh").remove("access").commit();   // hay que entrar de nuevo
            throw f;
        }
    }

    /** true si quedó todo al día. */
    static synchronized boolean sincronizar(Context c) {
        if (!Datos.conSesion(c)) return true;
        try {
            String t = token(c);
            boolean bien = true;
            JSONArray salen = Datos.sinEnviar(c);
            if (salen.length() > 0) {
                JSONArray cuerpo = new JSONArray();
                for (int i = 0; i < salen.length(); i++) { JSONObject m = new JSONObject(salen.getJSONObject(i).toString()); m.remove("u"); cuerpo.put(m); }
                try { Datos.enviadas(c, salen, new JSONArray(pedir("POST", "/rest/v1/marcas_widget", t, cuerpo.toString()))); }
                catch (Falla f) { bien = false; }   // quedan guardadas para la próxima
            }
            // primero las marcas y después los datos: si Órbita justo las incorpora en el medio, no se pierde ninguna
            String marcas;
            try { marcas = pedir("GET", "/rest/v1/marcas_widget?select=*&order=id", t, null); } catch (Falla f) { marcas = "[]"; bien = false; }
            JSONArray filas = new JSONArray(pedir("GET", "/rest/v1/datos?select=tareas:contenido-%3Etareas&user_id=eq." + Datos.prefs(c).getString("uid", ""), t, null));
            JSONArray tareas = filas.length() == 0 ? null : filas.getJSONObject(0).optJSONArray("tareas");
            Datos.recibidas(c, tareas == null ? "[]" : tareas.toString(), marcas);
            return bien;
        } catch (IOException | JSONException e) { return false; }
    }
}
