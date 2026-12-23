package br.com.isp360vision.tv;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.InputType;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.webkit.CookieManager;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.Toast;

// ISP360Vision TV: mostra a Central ao vivo em tela cheia, com a tela sempre ligada.
// Botão VOLTAR do controle abre o menu (recarregar, trocar endereço, sair).
public class MainActivity extends Activity {

  static final String PADRAO = "https://isp360vision.isp360vision-system.workers.dev/tv";
  private static final long ESPERA_RECONECTAR = 15000;   // tenta de novo a cada 15 s se cair
  private static final long RECARGA_GERAL = 6L * 3600000; // recarrega a página a cada 6 h

  private WebView web;
  private FrameLayout raiz;
  private final Handler h = new Handler(Looper.getMainLooper());
  private boolean caiu = false;

  private final Runnable reconecta = new Runnable() {
    @Override public void run() { if (web != null) { caiu = false; web.loadUrl(endereco()); } }
  };
  private final Runnable recargaGeral = new Runnable() {
    @Override public void run() {
      if (web != null && !caiu) web.reload();
      h.postDelayed(this, RECARGA_GERAL);
    }
  };

  @Override
  protected void onCreate(Bundle b) {
    super.onCreate(b);
    getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                         | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                         | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                         | WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
                         | WindowManager.LayoutParams.FLAG_FULLSCREEN);
    raiz = new FrameLayout(this);
    raiz.setBackgroundColor(Color.BLACK);
    raiz.setKeepScreenOn(true);
    setContentView(raiz);
    criaWeb();
    if (b == null || !restauraWeb(b)) web.loadUrl(endereco());
    h.postDelayed(recargaGeral, RECARGA_GERAL);
    primeiraVez();
  }

  private void criaWeb() {
    web = new WebView(this);
    web.setBackgroundColor(Color.BLACK);
    web.setKeepScreenOn(true);
    web.setFocusable(true);
    web.setFocusableInTouchMode(true);
    WebSettings s = web.getSettings();
    s.setJavaScriptEnabled(true);
    s.setDomStorageEnabled(true);
    s.setDatabaseEnabled(true);
    s.setLoadWithOverviewMode(true);
    s.setUseWideViewPort(true);
    s.setMediaPlaybackRequiresUserGesture(false);
    s.setCacheMode(WebSettings.LOAD_DEFAULT);
    s.setUserAgentString(s.getUserAgentString() + " ISP360VisionTV/1.0");
    CookieManager cm = CookieManager.getInstance();
    cm.setAcceptCookie(true);
    if (Build.VERSION.SDK_INT >= 21) cm.setAcceptThirdPartyCookies(web, true);

    web.setWebChromeClient(new WebChromeClient());
    web.setWebViewClient(new WebViewClient() {
      @Override
      public void onPageFinished(WebView v, String url) {
        CookieManager.getInstance().flush();   // guarda o pareamento da TV
      }

      @Override
      public void onReceivedError(WebView v, WebResourceRequest req, WebResourceError err) {
        if (Build.VERSION.SDK_INT >= 21 && req.isForMainFrame()) semConexao();
      }

      @SuppressWarnings("deprecation")
      @Override
      public void onReceivedError(WebView v, int code, String desc, String url) {
        if (Build.VERSION.SDK_INT < 23) semConexao();
      }

      @Override
      public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail d) {
        // o navegador interno travou: cria de novo e recarrega
        raiz.removeView(web);
        web.destroy();
        criaWeb();
        web.loadUrl(endereco());
        return true;
      }
    });
    raiz.addView(web, new FrameLayout.LayoutParams(
      FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
    web.requestFocus();
  }

  private boolean restauraWeb(Bundle b) {
    return web.restoreState(b) != null;
  }

  private void semConexao() {
    caiu = true;
    String html = "<html><body style='margin:0;background:#000;color:#e4e4e7;font-family:sans-serif;"
      + "display:flex;align-items:center;justify-content:center;height:100vh;text-align:center'>"
      + "<div><div style='font-size:48px;font-weight:700'>ISP360<span style='color:#4aa3ff'>Vision</span></div>"
      + "<div style='font-size:26px;margin-top:24px'>Sem conexão com o painel.</div>"
      + "<div style='font-size:20px;color:#a1a1aa;margin-top:10px'>Tentando de novo sozinho em alguns segundos...</div>"
      + "</div></body></html>";
    web.loadDataWithBaseURL(null, html, "text/html", "utf-8", null);
    h.removeCallbacks(reconecta);
    h.postDelayed(reconecta, ESPERA_RECONECTAR);
  }

  String endereco() {
    return prefs().getString("url", PADRAO);
  }

  private SharedPreferences prefs() {
    return getSharedPreferences("isp360", Context.MODE_PRIVATE);
  }

  private void telaCheia() {
    View d = getWindow().getDecorView();
    int f = View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
      | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
      | View.SYSTEM_UI_FLAG_FULLSCREEN;
    if (Build.VERSION.SDK_INT >= 19) f |= View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY;
    d.setSystemUiVisibility(f);
  }

  @Override
  public void onWindowFocusChanged(boolean foco) {
    super.onWindowFocusChanged(foco);
    if (foco) telaCheia();
  }

  @Override
  protected void onResume() {
    super.onResume();
    telaCheia();
    if (web != null) web.onResume();
  }

  @Override
  protected void onPause() {
    // não pausa o painel: ele precisa continuar atualizando
    super.onPause();
    CookieManager.getInstance().flush();
  }

  @Override
  protected void onSaveInstanceState(Bundle b) {
    super.onSaveInstanceState(b);
    if (web != null) web.saveState(b);
  }

  @Override
  protected void onDestroy() {
    h.removeCallbacksAndMessages(null);
    if (web != null) web.destroy();
    super.onDestroy();
  }

  @Override
  public boolean onKeyDown(int code, KeyEvent e) {
    if (code == KeyEvent.KEYCODE_BACK || code == KeyEvent.KEYCODE_MENU) {
      menu();
      return true;
    }
    return super.onKeyDown(code, e);
  }

  @Override
  public void onBackPressed() {
    menu();
  }

  private void menu() {
    String[] op = {"Recarregar o painel", "Trocar o endereço do painel",
                   "Permitir abrir sozinho ao ligar", "Sair do app"};
    new AlertDialog.Builder(this)
      .setTitle("ISP360Vision TV")
      .setItems(op, new DialogInterface.OnClickListener() {
        @Override public void onClick(DialogInterface di, int i) {
          if (i == 0) { caiu = false; web.loadUrl(endereco()); }
          else if (i == 1) trocaEndereco();
          else if (i == 2) pedePermissao(true);
          else finish();
        }
      })
      .setNegativeButton("Voltar ao painel", null)
      .show();
  }

  private void trocaEndereco() {
    final EditText ed = new EditText(this);
    ed.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
    ed.setText(endereco());
    ed.setSelectAllOnFocus(true);
    new AlertDialog.Builder(this)
      .setTitle("Endereço do painel")
      .setView(ed)
      .setPositiveButton("Salvar", new DialogInterface.OnClickListener() {
        @Override public void onClick(DialogInterface di, int i) {
          String u = ed.getText().toString().trim();
          if (u.isEmpty()) u = PADRAO;
          if (!u.startsWith("http://") && !u.startsWith("https://")) u = "https://" + u;
          prefs().edit().putString("url", u).apply();
          caiu = false;
          web.loadUrl(u);
        }
      })
      .setNeutralButton("Voltar ao padrão", new DialogInterface.OnClickListener() {
        @Override public void onClick(DialogInterface di, int i) {
          prefs().edit().remove("url").apply();
          caiu = false;
          web.loadUrl(PADRAO);
        }
      })
      .setNegativeButton("Cancelar", null)
      .show();
  }

  // No Android 10 ou mais novo, abrir sozinho ao ligar precisa da permissão "sobrepor a outros apps".
  private void pedePermissao(boolean avisaSeJaTem) {
    if (Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(this)) {
      if (avisaSeJaTem) Toast.makeText(this, "Pronto: o painel já abre sozinho quando o aparelho ligar.", Toast.LENGTH_LONG).show();
      return;
    }
    try {
      startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())));
      Toast.makeText(this, "Ative a permissão para o ISP360Vision TV e volte.", Toast.LENGTH_LONG).show();
    } catch (Exception ex) {
      Toast.makeText(this, "Este aparelho não tem essa tela. Veja o passo a passo do manual.", Toast.LENGTH_LONG).show();
    }
  }

  private void primeiraVez() {
    if (prefs().getBoolean("ja_abriu", false)) return;
    prefs().edit().putBoolean("ja_abriu", true).apply();
    h.postDelayed(new Runnable() {
      @Override public void run() {
        if (Build.VERSION.SDK_INT >= 29 && !Settings.canDrawOverlays(MainActivity.this)) pedePermissao(false);
        else Toast.makeText(MainActivity.this, "Dica: o botão VOLTAR do controle abre o menu.", Toast.LENGTH_LONG).show();
      }
    }, 4000);
  }
}
