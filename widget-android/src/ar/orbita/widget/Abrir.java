package ar.orbita.widget;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Bundle;

/** Abre Órbita: la app instalada si está, o el navegador. */
public class Abrir extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        String ancla = getIntent().getStringExtra("ancla");
        Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(Config.APP + (ancla == null ? "" : ancla))).addCategory(Intent.CATEGORY_BROWSABLE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        for (ResolveInfo r : getPackageManager().queryIntentActivities(i, PackageManager.MATCH_ALL))
            if (r.activityInfo.packageName.contains("webapk")) i.setPackage(r.activityInfo.packageName);
        try { startActivity(i); }
        catch (ActivityNotFoundException e) { i.setPackage(null); try { startActivity(i); } catch (ActivityNotFoundException x) { /* sin navegador */ } }
        Trabajo.alVolver(this);
        finish();
    }
}
