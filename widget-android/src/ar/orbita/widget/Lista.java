package ar.orbita.widget;

import android.content.Context;
import android.content.Intent;
import android.text.SpannableString;
import android.text.style.StrikethroughSpan;
import android.view.View;
import android.widget.RemoteViews;
import android.widget.RemoteViewsService;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class Lista extends RemoteViewsService {
    @Override public RemoteViewsFactory onGetViewFactory(Intent i) { return new Filas(getApplicationContext()); }

    static class Filas implements RemoteViewsFactory {
        private final Context c;
        private List<Tarea> tareas = new ArrayList<>();
        Filas(Context c) { this.c = c; }

        @Override public void onCreate() { }
        @Override public void onDestroy() { }
        @Override public void onDataSetChanged() { tareas = Datos.deHoy(c); }
        @Override public int getCount() { return tareas.size(); }
        @Override public RemoteViews getLoadingView() { return null; }
        @Override public int getViewTypeCount() { return 1; }
        @Override public long getItemId(int n) { return n < tareas.size() ? tareas.get(n).id.hashCode() : n; }
        @Override public boolean hasStableIds() { return false; }

        @Override public RemoteViews getViewAt(int n) {
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.fila);
            if (n >= tareas.size()) return v;
            Tarea t = tareas.get(n);
            String hoy = Datos.hoy(), era = t.clave(hoy);
            boolean si = t.estaHecha(hoy);
            SpannableString s = new SpannableString(t.texto);
            if (si) s.setSpan(new StrikethroughSpan(), 0, s.length(), 0);
            v.setTextViewText(R.id.texto, s);
            Widget.color(c, v, R.id.texto, "setTextColor", si ? Widget.SUAVE : Widget.TINTA);
            v.setImageViewResource(R.id.tilde, si ? R.drawable.hecha : R.drawable.sin_hacer);
            v.setContentDescription(R.id.tilde, si ? "Hecha" : "Sin hacer");
            Widget.color(c, v, R.id.tilde, "setColorFilter", Widget.FUERTE);
            boolean quedo = !si && era != null && era.compareTo(hoy) < 0;
            v.setViewVisibility(R.id.quedo, quedo ? View.VISIBLE : View.GONE);
            if (quedo) { LocalDate d = LocalDate.parse(era); v.setTextViewText(R.id.quedo, "Del " + d.getDayOfMonth() + "/" + d.getMonthValue()); }
            Widget.color(c, v, R.id.quedo, "setTextColor", Widget.SUAVE);
            v.setOnClickFillInIntent(R.id.fila, new Intent().putExtra("tarea", t.id));
            return v;
        }
    }
}
