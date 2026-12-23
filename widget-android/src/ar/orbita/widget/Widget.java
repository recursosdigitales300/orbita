package ar.orbita.widget;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.Build;
import android.view.View;
import android.widget.RemoteViews;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

public class Widget extends AppWidgetProvider {
    static final String TOCAR = "ar.orbita.widget.TOCAR", ACTUALIZAR = "ar.orbita.widget.ACTUALIZAR", DIA = "ar.orbita.widget.DIA";
    // color de día, color de noche (los mismos de Órbita)
    static final int[] FONDO = {0xFFFFFFFF, 0xFF221E4A}, TINTA = {0xFF3C3489, 0xFFEEEDFE}, SUAVE = {0xFF6A62C4, 0xFFB5AFF0}, FUERTE = {0xFF7F77DD, 0xFF9A93F0};

    static void color(Context c, RemoteViews v, int id, String metodo, int[] par) {
        String tema = Datos.prefs(c).getString("tema", "auto");
        if (tema.equals("auto") && Build.VERSION.SDK_INT >= 31) { v.setColorInt(id, metodo, par[0], par[1]); return; }
        boolean noche = tema.equals("auto") ? (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES : tema.equals("oscuro");
        v.setInt(id, metodo, par[noche ? 1 : 0]);
    }

    private static PendingIntent abrir(Context c, int n, Class<?> a, String ancla) {
        return PendingIntent.getActivity(c, n, new Intent(c, a).putExtra("ancla", ancla), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
    private static PendingIntent aviso(Context c, String accion, int extra) {
        return PendingIntent.getBroadcast(c, 0, new Intent(c, Widget.class).setAction(accion), PendingIntent.FLAG_UPDATE_CURRENT | extra);
    }

    static void pintar(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        int[] ids = m.getAppWidgetIds(new ComponentName(c, Widget.class));
        if (ids.length == 0) return;
        boolean sesion = Datos.conSesion(c);
        List<Tarea> hoy = Datos.deHoy(c);
        int hechas = 0;
        for (Tarea t : hoy) if (t.estaHecha(Datos.hoy())) hechas++;
        for (int id : ids) {
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget);
            color(c, v, R.id.fondo, "setColorFilter", FONDO);
            v.setInt(R.id.fondo, "setImageAlpha", Datos.prefs(c).getInt("fondo", 255));
            color(c, v, R.id.titulo, "setTextColor", TINTA);
            color(c, v, R.id.cuenta, "setTextColor", SUAVE);
            color(c, v, R.id.vacio, "setTextColor", SUAVE);
            color(c, v, R.id.mas, "setColorFilter", FUERTE);
            color(c, v, R.id.actualizar, "setColorFilter", FUERTE);
            v.setTextViewText(R.id.cuenta, !sesion || hoy.isEmpty() ? "" : hechas == hoy.size() ? "¡Todo listo!" : hechas + " de " + hoy.size());
            v.setTextViewText(R.id.vacio, !sesion ? "Tocá acá para entrar con tu cuenta de Órbita" : Datos.prefs(c).getLong("ultima", 0) == 0 ? "Trayendo tus pendientes…" : "No tenés nada pendiente para hoy");
            v.setViewVisibility(R.id.lista, sesion ? View.VISIBLE : View.GONE);
            v.setRemoteAdapter(R.id.lista, new Intent(c, Lista.class).setData(Uri.parse("orbita://lista/" + id)));
            v.setEmptyView(R.id.lista, R.id.vacio);
            v.setPendingIntentTemplate(R.id.lista, aviso(c, TOCAR, Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0));
            v.setOnClickPendingIntent(R.id.actualizar, aviso(c, ACTUALIZAR, PendingIntent.FLAG_IMMUTABLE));
            v.setOnClickPendingIntent(R.id.cabeza, sesion ? abrir(c, 1, Abrir.class, "") : abrir(c, 3, Principal.class, ""));
            v.setOnClickPendingIntent(R.id.vacio, sesion ? abrir(c, 1, Abrir.class, "") : abrir(c, 3, Principal.class, ""));
            v.setOnClickPendingIntent(R.id.mas, sesion ? abrir(c, 2, Abrir.class, "#pendiente") : abrir(c, 3, Principal.class, ""));
            m.updateAppWidget(id, v);
        }
        m.notifyAppWidgetViewDataChanged(ids, R.id.lista);
        // al empezar el día se rehace la lista, sin despertar el celu
        long manana = LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() + 5000;
        c.getSystemService(AlarmManager.class).set(AlarmManager.RTC, manana, aviso(c, DIA, PendingIntent.FLAG_IMMUTABLE));
    }

    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { Trabajo.programar(c); pintar(c); Trabajo.ahora(c); }

    @Override public void onReceive(Context c, Intent i) {
        String a = i.getAction();
        if (TOCAR.equals(a) && i.getStringExtra("tarea") != null) { Datos.tocar(c, i.getStringExtra("tarea")); pintar(c); Trabajo.ahora(c); }
        else if (ACTUALIZAR.equals(a) || DIA.equals(a)) { pintar(c); Trabajo.programar(c); Trabajo.ahora(c); }
        else super.onReceive(c, i);
    }
}
