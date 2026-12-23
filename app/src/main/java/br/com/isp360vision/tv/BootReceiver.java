package br.com.isp360vision.tv;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;

// Abre o painel sozinho quando o TV Box liga.
public class BootReceiver extends BroadcastReceiver {
  @Override
  public void onReceive(final Context ctx, Intent intent) {
    final PendingResult pr = goAsync();
    // espera alguns segundos para a rede subir
    new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
      @Override public void run() {
        try {
          Intent i = new Intent(ctx, MainActivity.class);
                                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
          ctx.startActivity(i);
        } catch (Exception ignored) {
        } finally {
          pr.finish();
        }
      }
    }, 8000);
  }
}
