package ar.orbita.widget;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.SharedPreferences;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import org.json.JSONException;

/** La única pantalla: entrar con la cuenta, poner el widget y elegir cómo se ve. */
public class Principal extends Activity {
    private LinearLayout caja;

    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        ScrollView s = new ScrollView(this);
        s.setBackgroundColor(getColor(R.color.papel)); s.setFillViewport(true);
        caja = new LinearLayout(this); caja.setOrientation(LinearLayout.VERTICAL);
        caja.setPadding(dp(24), dp(28), dp(24), dp(28));   // antes de Android 15 el sistema ya descuenta las barras
        s.addView(caja);
        s.setOnApplyWindowInsetsListener((v, i) -> {
            caja.setPadding(dp(24), i.getSystemWindowInsetTop() + dp(28), dp(24), i.getSystemWindowInsetBottom() + dp(28));
            return i;
        });
        setContentView(s);
        pintar();
    }

    private TextView texto(String t, int tam, int color, int arriba) {
        TextView v = new TextView(this); v.setText(t); v.setTextSize(tam); v.setTextColor(getColor(color)); v.setLineSpacing(0, 1.15f);
        poner(v, arriba); return v;
    }
    private void poner(View v, int arriba) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2); p.topMargin = dp(arriba); caja.addView(v, p);
    }
    private GradientDrawable forma(int color, int radio) { GradientDrawable g = new GradientDrawable(); g.setColor(getColor(color)); g.setCornerRadius(dp(radio)); return g; }
    private Button boton(String t, boolean lleno, Runnable r) {
        Button v = new Button(this); v.setText(t); v.setAllCaps(false); v.setTextSize(16); v.setStateListAnimator(null);
        v.setTextColor(getColor(lleno ? R.color.sobre : R.color.tinta)); v.setBackground(forma(lleno ? R.color.fuerte : R.color.ficha, 26));
        v.setMinHeight(dp(52)); v.setPadding(dp(16), dp(8), dp(16), dp(8)); v.setOnClickListener(x -> r.run()); return v;
    }
    private EditText campo(String t, int tipo, String autocompletar) {
        texto(t, 14, R.color.suave, 16);
        EditText v = new EditText(this); v.setInputType(InputType.TYPE_CLASS_TEXT | tipo); v.setAutofillHints(autocompletar); v.setContentDescription(t);
        v.setTextColor(getColor(R.color.tinta)); v.setTextSize(16); v.setBackground(forma(R.color.ficha, 16)); v.setPadding(dp(16), dp(14), dp(16), dp(14)); v.setSingleLine();
        poner(v, 6); return v;
    }

    private void pintar() {
        caja.removeAllViews();
        texto("Widget de Órbita", 26, R.color.tinta, 0);
        if (Datos.conSesion(this)) conSesion(); else entrar();
    }

    private void entrar() {
        texto("Entrá con el mismo mail y contraseña que usás en Órbita. Es una sola vez.", 15, R.color.suave, 8);
        EditText mail = campo("Mail", InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS, View.AUTOFILL_HINT_EMAIL_ADDRESS);
        EditText pass = campo("Contraseña", InputType.TYPE_TEXT_VARIATION_PASSWORD, View.AUTOFILL_HINT_PASSWORD);
        TextView error = texto("", 14, R.color.mal, 10);
        Button[] b = new Button[1];
        b[0] = boton("Entrar", true, () -> {
            String m = mail.getText().toString().trim(), p = pass.getText().toString();
            if (m.isEmpty() || p.isEmpty()) { error.setText("Completá el mail y la contraseña."); return; }
            b[0].setEnabled(false); b[0].setText("Entrando…"); error.setText("");
            new Thread(() -> {
                String falla = null;
                try { Nube.entrar(this, m, p); Nube.sincronizar(this); }
                catch (Nube.Falla f) { falla = f.codigo == 400 ? "Mail o contraseña incorrectos." : f.codigo == 429 ? "Demasiados intentos. Esperá un ratito y probá de nuevo." : "No se pudo entrar (error " + f.codigo + ")."; }
                catch (IOException | JSONException e) { falla = "No hay conexión a internet."; }
                String f = falla;
                runOnUiThread(() -> {
                    if (f != null) { error.setText(f); b[0].setEnabled(true); b[0].setText("Entrar"); return; }
                    Trabajo.programar(this); Widget.pintar(this); pintar();
                });
            }).start();
        });
        poner(b[0], 12);
    }

    private void conSesion() {
        SharedPreferences p = Datos.prefs(this);
        long u = p.getLong("ultima", 0);
        TextView estado = texto(u == 0 ? "Todavía no pude traer tus pendientes." : "Tus pendientes están al día. Última vez: " + new SimpleDateFormat("d/M HH:mm", Locale.ROOT).format(new Date(u)) + ".", 15, R.color.suave, 8);
        poner(boton("Poner el widget en la pantalla", true, () -> {
            AppWidgetManager m = getSystemService(AppWidgetManager.class);
            if (!m.isRequestPinAppWidgetSupported() || !m.requestPinAppWidget(new ComponentName(this, Widget.class), null, null))
                estado.setText("Mantené apretado un lugar vacío de la pantalla principal, tocá Widgets y buscá Órbita.");
        }), 20);
        poner(boton("Actualizar ahora", false, () -> {
            estado.setText("Actualizando…");
            new Thread(() -> { boolean bien = Nube.sincronizar(this); Widget.pintar(this); runOnUiThread(() -> { pintar(); if (!bien) ((TextView) caja.getChildAt(1)).setText("No se pudo actualizar todo. Se reintenta solo."); }); }).start();
        }), 10);
        texto("Color", 14, R.color.suave, 24);
        opciones(new String[]{"Como el celu", "Claro", "Oscuro"}, new String[]{"auto", "claro", "oscuro"}, p.getString("tema", "auto"), x -> p.edit().putString("tema", x).commit());
        texto("Fondo", 14, R.color.suave, 16);
        opciones(new String[]{"Entero", "Suave", "Muy suave"}, new String[]{"255", "205", "140"}, "" + p.getInt("fondo", 255), x -> p.edit().putInt("fondo", Integer.parseInt(x)).commit());
        texto("En el widget: tocá una tarea para marcarla, el + para agregar otra y el título para abrir Órbita. Lo que cambies en Órbita puede tardar unos minutos en verse acá.", 14, R.color.suave, 24);
        poner(boton("Cerrar sesión", false, () -> new Thread(() -> { Nube.salir(this); Widget.pintar(this); runOnUiThread(this::pintar); }).start()), 24);
    }

    private interface Elegir { void usar(String v); }
    private void opciones(String[] nombres, String[] valores, String actual, Elegir e) {
        LinearLayout f = new LinearLayout(this); f.setGravity(Gravity.CENTER);
        for (int i = 0; i < nombres.length; i++) {
            String v = valores[i];
            Button b = boton(nombres[i], v.equals(actual), () -> { e.usar(v); Widget.pintar(this); pintar(); });
            b.setTextSize(14); b.setPadding(dp(4), 0, dp(4), 0); b.setSelected(v.equals(actual));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1); if (i > 0) p.leftMargin = dp(8); f.addView(b, p);
        }
        poner(f, 6);
    }
}
