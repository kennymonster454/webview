package com.kenny.webview;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.content.Intent;
import android.net.Uri;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.inputmethod.EditorInfo;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.*;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.net.URLEncoder;
import java.net.URL;
import java.net.HttpURLConnection;
import java.util.*;

public class MainActivity extends Activity {
    private LinearLayout root, tabStrip, toolbar, content;
    private EditText address;
    private Button backButton, forwardButton, reloadButton, homeButton, newTabButton, menuButton;
    private final ArrayList<Tab> tabs = new ArrayList<>();
    private int activeTab = -1;
    private JSONObject wp;
    private File wpDirectory;
    private static final int PICK_HTML = 72;
    private static final String HOME = "wp://home";
    private static final int INK = Color.rgb(17, 15, 34);
    private static final int PANEL = Color.rgb(35, 28, 61);
    private static final int PURPLE = Color.rgb(119, 86, 235);
    private static final int CYAN = Color.rgb(66, 211, 220);
    private static final int TEXT = Color.rgb(248, 246, 255);

    private static class Tab {
        String id, title = "New tab", url = HOME;
        WebView view;
        TextView chip;
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.rgb(25, 19, 48));
        getWindow().setNavigationBarColor(Color.rgb(16, 14, 29));
        wpDirectory = new File(getFilesDir(), "WP");
        if (!wpDirectory.exists()) wpDirectory.mkdirs();
        loadWp();
        buildUi();
        if (getPreferences(0).getBoolean("restore", true)) restoreTabs();
        if (tabs.isEmpty()) addTab(HOME);
    }

    private void loadWp() {
        File active = new File(wpDirectory, "active.wp");
        try {
            if (!active.exists()) {
                try (InputStream in = getAssets().open("default.wp")) { write(active, read(in)); }
            }
            wp = new JSONObject(read(new FileInputStream(active)));
            if (!"WEB_PROFILE".equals(wp.optString("format"))) throw new Exception("Not a Web Profile");
        } catch (Exception e) {
            try (InputStream in = getAssets().open("default.wp")) { wp = new JSONObject(read(in)); }
            catch (Exception ignored) { wp = new JSONObject(); }
        }
    }

    private void buildUi() {
        root = new LinearLayout(this); root.setOrientation(1); root.setBackgroundColor(INK);
        tabStrip = new LinearLayout(this); tabStrip.setOrientation(0); tabStrip.setGravity(Gravity.CENTER_VERTICAL);
        tabStrip.setPadding(7,6,7,6); tabStrip.setBackgroundColor(Color.rgb(35, 27, 59));
        HorizontalScrollView tabsScroll = new HorizontalScrollView(this); tabsScroll.setHorizontalScrollBarEnabled(false);
        tabsScroll.addView(tabStrip);
        root.addView(tabsScroll, new LinearLayout.LayoutParams(-1,48));

        toolbar = new LinearLayout(this); toolbar.setOrientation(0); toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setPadding(7,7,7,8); toolbar.setBackgroundColor(Color.rgb(25, 19, 48));
        backButton = toolButton("‹", v -> goBack());
        forwardButton = toolButton("›", v -> goForward());
        reloadButton = toolButton("↻", v -> { if (current()!=null) current().view.reload(); });
        homeButton = toolButton("⌂", v -> navigate(HOME));
        address = new EditText(this); address.setSingleLine(true); address.setTextColor(Color.WHITE);
        address.setHintTextColor(Color.LTGRAY); address.setHint("Search or enter address");
        address.setTextSize(14); address.setSelectAllOnFocus(true); address.setImeOptions(EditorInfo.IME_ACTION_GO);
        address.setPadding(14,0,14,0); address.setBackground(addressShape());
        address.setHintTextColor(Color.rgb(184, 174, 211));
        address.setElevation(dp(2));
        toolbar.addView(address,new LinearLayout.LayoutParams(0,44,1));
        Button go = toolButton("GO", v -> submitAddress());
        newTabButton = toolButton("+", v -> addTab(HOME));
        menuButton = toolButton("⋮", v -> showMenu());
        address.setOnEditorActionListener((v,a,e)->{submitAddress();return true;});
        root.addView(toolbar,new LinearLayout.LayoutParams(-1,-2));

        content = new LinearLayout(this); content.setOrientation(1); content.setBackgroundColor(INK);
        root.addView(content,new LinearLayout.LayoutParams(-1,0,1));
        setContentView(root);
    }

    private Button toolButton(String label, View.OnClickListener click) {
        Button b = new Button(this); b.setText(label); b.setTextSize(13); b.setMinWidth(42);
        b.setAllCaps(false); b.setTypeface(Typeface.DEFAULT, Typeface.BOLD); b.setTextColor(TEXT);
        b.setPadding(7,0,7,0); b.setBackground(buttonShape(label)); b.setElevation(dp(2));
        b.setOnClickListener(click);
        toolbar.addView(b,new LinearLayout.LayoutParams(-2,44));
        return b;
    }

    private int dp(float value) { return (int)(value * getResources().getDisplayMetrics().density + 0.5f); }

    private GradientDrawable rounded(int color, int strokeColor, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        if (strokeColor != Color.TRANSPARENT) d.setStroke(dp(1), strokeColor);
        return d;
    }

    private android.graphics.drawable.Drawable addressShape() {
        return rounded(Color.rgb(43, 35, 72), Color.rgb(103, 82, 160), 18);
    }

    private android.graphics.drawable.Drawable buttonShape(String label) {
        int color = label.equals("GO") ? PURPLE :
            (label.equals("+") ? Color.rgb(35, 112, 125) :
            (label.equals("⋮") ? Color.rgb(75, 54, 121) : PANEL));
        int stroke = label.equals("GO") ? Color.rgb(157, 132, 255) :
            (label.equals("+") ? CYAN : Color.rgb(83, 69, 125));
        return rounded(color, stroke, 13);
    }

    private android.graphics.drawable.Drawable tabShape(boolean active) {
        return rounded(active ? Color.rgb(103, 72, 204) : Color.rgb(48, 39, 75),
            active ? Color.rgb(174, 151, 255) : Color.rgb(72, 59, 105), 13);
    }

    private Tab current() { return activeTab>=0 && activeTab<tabs.size()?tabs.get(activeTab):null; }

    private void addTab(String url) {
        Tab tab = new Tab(); tab.id = UUID.randomUUID().toString();
        WebView view = new WebView(this); tab.view = view;
        view.addJavascriptInterface(new WebProfileBridge(), "WebProfileBridge");
        WebSettings s = view.getSettings();
        s.setJavaScriptEnabled(wp.optJSONObject("settings")==null || wp.optJSONObject("settings").optBoolean("javascript",true));
        s.setDomStorageEnabled(wp.optJSONObject("settings")==null || wp.optJSONObject("settings").optBoolean("domStorage",true));
        s.setDatabaseEnabled(true); s.setAllowFileAccess(true); s.setAllowContentAccess(true);
        s.setSupportMultipleWindows(false); s.setJavaScriptCanOpenWindowsAutomatically(false);
        CookieManager.getInstance().setAcceptCookie(true);
        view.setWebChromeClient(new WebChromeClient() {
            @Override public void onReceivedTitle(WebView v,String title) {
                if (title!=null && tabs.contains(tab)) { tab.title=title; refreshTabStrip(); }
            }
        });
        view.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest request) {
                String next=request.getUrl().toString();
                if (next.startsWith("wp://")) { if (tabs.contains(tab)) { selectTab(tabs.indexOf(tab)); navigate(next); } return true; }
                return false;
            }
            @Override public void onPageFinished(WebView v,String url) {
                if (tabs.contains(tab) && tabs.get(activeTab)==tab) {
                    tab.url = displayUrl(url); address.setText(tab.url);
                    tab.title = v.getTitle()==null?"Tab":v.getTitle();
                    refreshTabStrip();
                    saveTabs();
                }
                injectExtensions(v);
            }
        });
        tabs.add(tab); selectTab(tabs.size()-1);
        loadAddress(tab,url);
    }

    private String displayUrl(String url) {
        if (url==null) return HOME;
        if (url.startsWith("https://webview.local/")) return "wp://"+url.substring("https://webview.local/".length()).replace("/", "");
        return url;
    }

    private void selectTab(int index) {
        if (index<0||index>=tabs.size()) return;
        activeTab=index; content.removeAllViews();
        Tab tab=current();
        if (tab.view.getParent()!=null) ((ViewGroup)tab.view.getParent()).removeView(tab.view);
        content.addView(tab.view,new LinearLayout.LayoutParams(-1,-1));
        address.setText(tab.url);
        refreshTabStrip();
        backButton.setEnabled(tab.view.canGoBack()); forwardButton.setEnabled(tab.view.canGoForward());
    }

    private void refreshTabStrip() {
        if (tabStrip==null) return;
        tabStrip.removeAllViews();
        for (int i=0;i<tabs.size();i++) {
            final int index=i; Tab tab=tabs.get(i);
            Button chip=new Button(this); String name=tab.title==null?"Tab":tab.title;
            if(name.length()>13) name=name.substring(0,12)+"…";
            chip.setText((i==activeTab?"● ":"")+name); chip.setTextSize(11); chip.setAllCaps(false);
            chip.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            chip.setTextColor(i==activeTab?Color.WHITE:Color.rgb(211,203,232));
            chip.setPadding(9,0,9,0); chip.setMinWidth(70);
            chip.setBackground(tabShape(i==activeTab)); chip.setElevation(i==activeTab?dp(3):0);
            chip.setOnClickListener(v->{ if (index<tabs.size()) selectTab(index); });
            chip.setOnLongClickListener(v->{new AlertDialog.Builder(this).setItems(new String[]{"Switch to tab","Close tab"},(d,which)->{if(which==0)selectTab(index);else closeTab(index);}).show();return true;});
            chip.setTag(i); tabStrip.addView(chip);
        }
    }

    private void closeTab(int index) {
        if(index<0||index>=tabs.size())return;
        Tab t=tabs.remove(index); t.view.stopLoading(); t.view.destroy();
        if(tabs.isEmpty()){activeTab=-1;addTab(HOME);return;}
        if(activeTab>=tabs.size())activeTab=tabs.size()-1; else if(index<activeTab)activeTab--;
        selectTab(activeTab); saveTabs();
    }

    private void submitAddress() { navigate(address.getText().toString().trim()); }
    private void navigate(String input) {
        if(input==null||input.trim().isEmpty())return;
        if(current()==null){addTab(input);return;}
        loadAddress(current(),input.trim());
    }

    private String normalizeShortcutText(String value) {
        return value == null ? "" : value.toLowerCase(Locale.ROOT)
            .replaceAll("[^a-z0-9]+", " ").trim().replaceAll("\\s+", " ");
    }

    private JSONObject findShortcut(String input) {
        JSONArray shortcuts = wp.optJSONArray("shortcuts");
        if (shortcuts == null) return null;
        String phrase = normalizeShortcutText(input);
        if (phrase.length() < 12) return null;
        JSONObject best = null;
        int bestScore = Integer.MIN_VALUE;
        for (int i = 0; i < shortcuts.length(); i++) {
            JSONObject item = shortcuts.optJSONObject(i);
            if (item == null) continue;
            String trigger = normalizeShortcutText(item.optString("trigger", ""));
            if (trigger.isEmpty()) continue;
            int score = Integer.MIN_VALUE;
            if (phrase.equals(trigger)) score = 300000 + trigger.length();
            else if (phrase.contains(trigger)) score = 200000 + trigger.length();
            else if (trigger.contains(phrase)) score = 100000 - trigger.length();
            if (score > bestScore) {
                bestScore = score;
                best = item;
            }
        }
        return best;
    }

    private void loadAddress(Tab tab,String input) {
        JSONObject shortcut = findShortcut(input);
        if (shortcut != null) {
            String id = shortcut.optString("id", "");
            showInternal(tab, shortcut.optString("title", "Web page"),
                shortcut.optString("html", "<h1>Empty WP page</h1>"), id);
            return;
        }
        String value=input;
        if(!value.matches("(?i)^[a-z][a-z0-9+.-]*:.*")) {
            if(value.contains(" ") || !value.contains(".")) {
                String pattern=wp.optString("searchUrl","https://www.google.com/search?q=%s");
                try { value=pattern.replace("%s",URLEncoder.encode(value,"UTF-8")); }
                catch(Exception ignored) {}
            } else value="https://"+value;
        }
        if(value.startsWith("wp:")) { loadWpAddress(tab,value); return; }
        if(value.startsWith("http://")||value.startsWith("https://")||value.startsWith("file://")||value.startsWith("content://")) {
            tab.url=value; tab.view.loadUrl(value); if(tab==current())address.setText(value); saveTabs(); return;
        }
        if(value.startsWith("about:")) { tab.view.loadUrl(value); return; }
        Toast.makeText(this,"Unsupported address. Use a website or wp: address.",Toast.LENGTH_SHORT).show();
    }

    private void loadWpAddress(Tab tab,String value) {
        String key=value.substring(3).replaceFirst("^//","");
        if(key.isEmpty())key="home";
        if(key.equalsIgnoreCase("extensions")) { showInternal(tab,"Extensions",extensionsHtml()); return; }
        if(key.equalsIgnoreCase("profiles")) { showInternal(tab,"Web Profiles",profilesHtml()); return; }
        if(key.equalsIgnoreCase("store")) { showInternal(tab,"WP Store",storeHtml()); loadWpStore(tab); return; }
        if(key.equalsIgnoreCase("newtab"))key="home";
        JSONArray shortcuts=wp.optJSONArray("shortcuts");
        if(shortcuts!=null) for(int i=0;i<shortcuts.length();i++) {
            JSONObject item=shortcuts.optJSONObject(i); if(item==null)continue;
            if(key.equalsIgnoreCase(item.optString("id",""))||key.equalsIgnoreCase(item.optString("trigger",""))) {
                showInternal(tab,item.optString("title","Web page"),item.optString("html","<h1>Empty WP page</h1>"),key); return;
            }
        }
        if(key.equalsIgnoreCase("home")) {
            JSONObject home=null;
            if(shortcuts!=null)for(int i=0;i<shortcuts.length();i++){JSONObject x=shortcuts.optJSONObject(i);if(x!=null&&x.optString("id").equals("home")){home=x;break;}}
            showInternal(tab,"Home",home==null?"<h1>Welcome to WebView</h1>":home.optString("html","<h1>Welcome</h1>"),"home");return;
        }
        Toast.makeText(this,"No WP page or shortcut named: "+key,Toast.LENGTH_SHORT).show();
    }

    private void showInternal(Tab tab,String title,String html) { showInternal(tab,title,html,"home"); }
    private void showInternal(Tab tab,String title,String html,String route) {
        tab.url="wp://"+route; tab.title=title;
        tab.view.loadDataWithBaseURL("https://webview.local/"+route+"/",html,"text/html","UTF-8",null);
        if(tab==current())address.setText(tab.url);
        refreshTabStrip(); saveTabs();
    }

    private void injectExtensions(WebView view) {
        JSONArray extensions=wp.optJSONArray("extensions"); if(extensions==null)return;
        for(int i=0;i<extensions.length();i++) {
            JSONObject ext=extensions.optJSONObject(i); if(ext==null||!ext.optBoolean("enabled",false))continue;
            String script=ext.optString("script",""); if(!script.isEmpty())view.evaluateJavascript("(function(){try{"+script+"}catch(e){}})();",null);
        }
    }

    private String extensionsHtml() {
        StringBuilder h=new StringBuilder("<!doctype html><meta name='viewport' content='width=device-width,initial-scale=1'><body style='font:16px Arial;background:#111827;color:white;padding:24px'><h1>Extensions</h1><p>Extensions are defined by your active .wp Web Profile.</p>");
        JSONArray a=wp.optJSONArray("extensions");
        if(a!=null)for(int i=0;i<a.length();i++){JSONObject x=a.optJSONObject(i);if(x==null)continue;h.append("<section style='padding:14px;margin:12px 0;background:#1f2937;border-radius:12px'><b>").append(escape(x.optString("name",x.optString("id")))).append("</b><p>").append(escape(x.optString("description",""))).append("</p><p>Status: ").append(x.optBoolean("enabled",false)?"Enabled":"Disabled").append("</p></section>");}
        h.append("<p>Manage extension enabled states in the .wp file.</p></body>");return h.toString();
    }

    private String profilesHtml() {
        String version = wp.optString("profileVersion", "unknown");
        StringBuilder h = new StringBuilder("<!doctype html><meta name='viewport' content='width=device-width,initial-scale=1'><body style='font:16px Arial;background:#111827;color:white;padding:24px'><h1>Web Profiles</h1><section style='padding:18px;background:#1f2937;border-radius:14px'><h2 style='margin-top:0'>");
        h.append(escape(wp.optString("name", "Unnamed"))).append("</h2><p>Installed version: ").append(escape(version));
        h.append("</p><p>Saved on this device.</p><button onclick='location.href=\"wp://store\"' style='width:100%;padding:14px;border:0;border-radius:10px;background:#6748cc;color:white;font-size:16px;font-weight:bold'>Browse WP Store</button></section></body>");
        return h.toString();
    }

    private String storeHtml() {
        return "<!doctype html><meta name='viewport' content='width=device-width,initial-scale=1'><body style='font:16px Arial;background:#111827;color:white;padding:24px'><h1>WP Store</h1><p style='color:#aeb4c2'>Browse Web Profiles published in the WebView repository's wp-store folder.</p><div id='items'>Loading Web Profiles…</div><button onclick='WebProfileBridge.refreshStore()' style='margin-top:16px;width:100%;padding:13px;border:0;border-radius:10px;background:#374151;color:white'>Refresh Store</button><script>function storeItems(json){let items=JSON.parse(json),box=document.getElementById('items');box.innerHTML='';if(!items.length){box.textContent='No .wp files found in the store yet.';return;}items.forEach(x=>{let card=document.createElement('section');card.style='padding:16px;margin:12px 0;background:#1f2937;border-radius:12px';let title=document.createElement('b');title.textContent=x.name;let p=document.createElement('p');p.textContent=x.version?'Version '+x.version:'Web Profile';let b=document.createElement('button');b.textContent='Download & Install';b.style='width:100%;padding:12px;border:0;border-radius:9px;background:#6748cc;color:white;font-weight:bold';b.onclick=()=>WebProfileBridge.installWp(x.url,x.file);card.append(title,p,b);box.append(card);});}</script></body>";
    }

    private class WebProfileBridge {
        @JavascriptInterface public void refreshStore() { runOnUiThread(() -> { if(current()!=null) loadWpStore(current()); }); }
        @JavascriptInterface public void installWp(String url, String file) { installStoreWp(url, file); }
    }

    private void loadWpStore(Tab tab) {
        new Thread(() -> {
            HttpURLConnection connection=null;
            try {
                URL url=new URL("https://api.github.com/repos/kennymonster454/webview/contents/wp-store");
                connection=(HttpURLConnection)url.openConnection();
                connection.setConnectTimeout(12000); connection.setReadTimeout(12000);
                connection.setRequestProperty("Accept","application/vnd.github+json");
                String json; try(InputStream in=connection.getInputStream()){json=read(in);}
                JSONArray files=new JSONArray(json), entries=new JSONArray();
                for(int i=0;i<files.length();i++) {
                    JSONObject item=files.optJSONObject(i); if(item==null)continue;
                    String name=item.optString("name","");
                    if(!name.toLowerCase(Locale.ROOT).endsWith(".wp"))continue;
                    JSONObject entry=new JSONObject();
                    entry.put("name",name); entry.put("file",name); entry.put("url",item.optString("download_url",""));
                    entries.put(entry);
                }
                String payload=entries.toString();
                runOnUiThread(() -> { if(tabs.contains(tab) && !isFinishing()) tab.view.evaluateJavascript("storeItems("+JSONObject.quote(payload)+")",null); });
            } catch(Exception e) {
                String message=e.getMessage()==null?"Could not load store":e.getMessage();
                runOnUiThread(() -> { if(tabs.contains(tab) && !isFinishing()) tab.view.evaluateJavascript("document.getElementById('items').textContent="+JSONObject.quote("Store unavailable: "+message),null); });
            } finally { if(connection!=null)connection.disconnect(); }
        }).start();
    }

    private void installStoreWp(String downloadUrl, String filename) {
        if(downloadUrl==null || !downloadUrl.startsWith("https://raw.githubusercontent.com/kennymonster454/webview/main/wp-store/") || filename==null || !filename.matches("[A-Za-z0-9._-]+\\.wp")) {
            runOnUiThread(() -> Toast.makeText(this,"Invalid WP Store download.",Toast.LENGTH_LONG).show()); return;
        }
        new Thread(() -> {
            HttpURLConnection connection=null;
            try {
                connection=(HttpURLConnection)new URL(downloadUrl).openConnection();
                connection.setConnectTimeout(12000); connection.setReadTimeout(12000);
                String raw; try(InputStream in=connection.getInputStream()){raw=read(in);}
                JSONObject candidate=new JSONObject(raw);
                if(!"WEB_PROFILE".equals(candidate.optString("format")))throw new IOException("This file is not a WEB_PROFILE.");
                write(new File(wpDirectory,filename),raw);
                write(new File(wpDirectory,"active.wp"),raw);
                runOnUiThread(() -> {
                    wp=candidate;
                    Toast.makeText(this,"Installed "+candidate.optString("name",filename),Toast.LENGTH_LONG).show();
                    if(current()!=null)navigate("wp://home");
                });
            } catch(Exception e) {
                String msg=e.getMessage()==null?"Download failed":e.getMessage();
                runOnUiThread(() -> Toast.makeText(this,"WP install failed: "+msg,Toast.LENGTH_LONG).show());
            } finally { if(connection!=null)connection.disconnect(); }
        }).start();
    }

    private int compareVersions(String a, String b) {
        String[] x = a.split("\\.");
        String[] y = b.split("\\.");
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int xi = i < x.length ? parseVersionPart(x[i]) : 0;
            int yi = i < y.length ? parseVersionPart(y[i]) : 0;
            if (xi != yi) return Integer.compare(xi, yi);
        }
        return 0;
    }

    private int parseVersionPart(String part) {
        String digits = part.replaceAll("[^0-9].*$", "");
        try { return Integer.parseInt(digits); } catch (Exception ignored) { return 0; }
    }

    private void showMenu() {
        String[] items={"New tab","Extensions","Web Profiles","WP Store","Open local HTML","Close current tab"};
        new AlertDialog.Builder(this).setTitle("WebView").setItems(items,(d,n)->{
            switch(n){
                case 0:addTab(HOME);break;
                case 1:navigate("wp://extensions");break;
                case 2:navigate("wp://profiles");break;
                case 3:navigate("wp://store");break;
                case 4:pickHtml();break;
                case 5:if(current()!=null)closeTab(activeTab);break;
            }
        }).show();
    }

    private void pickHtml() {
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("text/html");i.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(i,PICK_HTML);
    }
    @Override protected void onActivityResult(int requestCode,int resultCode,Intent data) {
        super.onActivityResult(requestCode,resultCode,data);
        if(resultCode!=RESULT_OK||data==null||data.getData()==null)return;
        try(InputStream in=getContentResolver().openInputStream(data.getData())) {
            String raw=read(in);
            if(requestCode==PICK_HTML) {
                String html=raw; if(current()==null)addTab(HOME);
                showInternal(current(),data.getData().getLastPathSegment(),html,"imported-html");
            }
        } catch(Exception e) { Toast.makeText(this,"Could not open file: "+e.getMessage(),Toast.LENGTH_LONG).show(); }
    }

    private void goBack() { if(current()!=null){if(current().view.canGoBack())current().view.goBack();else if(tabs.size()>1)closeTab(activeTab);} }
    private void goForward() { if(current()!=null&&current().view.canGoForward())current().view.goForward(); }

    private void saveTabs() {
        try {
            JSONArray a=new JSONArray();for(Tab t:tabs)a.put(new JSONObject().put("url",t.url).put("title",t.title));
            getPreferences(0).edit().putString("tabs",a.toString()).putInt("active",activeTab).apply();
        }catch(Exception ignored){}
    }
    private void restoreTabs() {
        try {
            JSONArray a=new JSONArray(getPreferences(0).getString("tabs","[]"));
            for(int i=0;i<a.length()&&i<8;i++){JSONObject x=a.getJSONObject(i);Tab t=new Tab();t.id=UUID.randomUUID().toString();t.url=x.optString("url",HOME);t.title=x.optString("title","Tab");t.view=new WebView(this);tabs.add(t);}
            if(!tabs.isEmpty()){int selected=Math.max(0,Math.min(tabs.size()-1,getPreferences(0).getInt("active",0)));for(int i=0;i<tabs.size();i++){Tab t=tabs.get(i);configureRestoredTab(t); }selectTab(selected);for(Tab t:tabs)loadAddress(t,t.url);}
        }catch(Exception ignored){tabs.clear();activeTab=-1;}
    }
    private void configureRestoredTab(Tab tab) {
        WebSettings s=tab.view.getSettings();s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);s.setAllowFileAccess(true);s.setAllowContentAccess(true);
        tab.view.addJavascriptInterface(new WebProfileBridge(), "WebProfileBridge");
        tab.view.setWebChromeClient(new WebChromeClient(){
            @Override public void onReceivedTitle(WebView v,String title){if(title!=null){tab.title=title;refreshTabStrip();}}
        });
        tab.view.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest request) {
                String next=request.getUrl().toString();
                if(next.startsWith("wp://")){if(tabs.contains(tab)){selectTab(tabs.indexOf(tab));navigate(next);}return true;}
                return false;
            }
            @Override public void onPageFinished(WebView v,String url){tab.url=displayUrl(url);if(tab==current())address.setText(tab.url);injectExtensions(v);saveTabs();}
        });
    }
    private void write(File f,String value)throws Exception {try(FileOutputStream o=new FileOutputStream(f)){o.write(value.getBytes("UTF-8"));}}
    private String read(InputStream in)throws Exception {ByteArrayOutputStream b=new ByteArrayOutputStream();byte[] x=new byte[8192];int n;while((n=in.read(x))>0)b.write(x,0,n);return b.toString("UTF-8");}
    private String escape(String s){return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;");}

    @Override public void onBackPressed() { if(current()!=null&&current().view.canGoBack())current().view.goBack();else if(tabs.size()>1)closeTab(activeTab);else super.onBackPressed(); }
    @Override protected void onPause(){saveTabs();super.onPause();}
    @Override protected void onDestroy(){for(Tab t:tabs){try{t.view.destroy();}catch(Exception ignored){}}tabs.clear();super.onDestroy();}
}
