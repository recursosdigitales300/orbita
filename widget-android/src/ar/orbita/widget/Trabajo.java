package ar.orbita.widget;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;

/** Trae los pendientes: cada 15 minutos, al marcar algo y un rato después de abrir Órbita. */
public class Trabajo extends JobService {
    private static final int CADA_RATO = 1, AHORA = 2, DESPUES = 10;

    private static JobInfo.Builder armar(Context c, int id) { return new JobInfo.Builder(id, new ComponentName(c, Trabajo.class)); }

    static void programar(Context c) {
        JobScheduler js = c.getSystemService(JobScheduler.class);
        if (js.getPendingJob(CADA_RATO) == null) js.schedule(armar(c, CADA_RATO).setPeriodic(15 * 60000L).setPersisted(true).build());
    }
    static void ahora(Context c) {
        c.getSystemService(JobScheduler.class).schedule(armar(c, AHORA).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).build());
    }
    static void alVolver(Context c) {
        int[] min = {1, 3, 10};
        for (int i = 0; i < min.length; i++)
            c.getSystemService(JobScheduler.class).schedule(armar(c, DESPUES + i).setMinimumLatency(min[i] * 60000L).setOverrideDeadline(min[i] * 60000L + 30000).build());
    }

    @Override public boolean onStartJob(JobParameters p) {
        new Thread(() -> {
            boolean bien = Nube.sincronizar(this);
            Widget.pintar(this);
            jobFinished(p, !bien && p.getJobId() == AHORA);
        }).start();
        return true;
    }
    @Override public boolean onStopJob(JobParameters p) { return p.getJobId() == AHORA; }
}
