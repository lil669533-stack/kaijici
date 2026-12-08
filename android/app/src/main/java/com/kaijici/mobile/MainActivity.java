package com.kaijici.mobile;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.util.AtomicFile;
import android.webkit.*;
import android.widget.Toast;
import org.json.JSONObject;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final String HOME = "https://kaijici.local/index.html";
    private static final int CHOOSE=100, EXPORT=101, RESTORE=102;
    private static final int MAX=16*1024*1024;
    private WebView web;
    private TextToSpeech tts;
    private boolean ready;
    private AtomicFile state;
    private ValueCallback<Uri[]> picker;
    private String pendingExport;
    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        state = new AtomicFile(new File(getFilesDir(), "progress.json"));
        tts = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS && tts != null) {
                int result=tts.setLanguage(Locale.UK);
                ready=result!=TextToSpeech.LANG_MISSING_DATA && result!=TextToSpeech.LANG_NOT_SUPPORTED;
            }
        });
        web=new WebView(this);
        WebSettings s=web.getSettings();
        s.setJavaScriptEnabled(true); s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false); s.setAllowContentAccess(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        web.addJavascriptInterface(new Bridge(), "AndroidStudy");
        web.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest req) { return !trusted(req.getUrl()); }
            @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest req) {
                Uri u=req.getUrl();
                if(!trusted(u)) return missing();
                String path=u.getPath();
                if(path==null || path.equals("/")) path="/index.html";
                if(path.contains("..") || path.contains("\\")) return missing();
                try {
                    String type=path.endsWith(".js")?"application/javascript":path.endsWith(".css")?"text/css":path.endsWith(".json")?"application/json":path.endsWith(".png")?"image/png":path.endsWith(".webmanifest")?"application/manifest+json":"text/html";
                    return new WebResourceResponse(type, path.endsWith(".png")?null:"UTF-8", getAssets().open("web"+path));
                } catch(IOException ex){return missing();}
            }
        });
        web.setWebChromeClient(new WebChromeClient(){
            @Override public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
                if(picker!=null) picker.onReceiveValue(null);
                picker=cb;
                try { startActivityForResult(p.createIntent(),CHOOSE); }
                catch(Exception e){picker.onReceiveValue(null);picker=null;toast("无法打开文件选择器");}
                return true;
            }
        });
        setContentView(web); web.loadUrl(HOME);
    }
    private boolean trusted(Uri u){return "https".equals(u.getScheme()) && "kaijici.local".equals(u.getHost()) && (u.getPort()==-1 || u.getPort()==443);}
    private WebResourceResponse missing(){return new WebResourceResponse("text/plain","UTF-8",404,"Not Found",null,new ByteArrayInputStream(new byte[0]));}
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    private static String read(InputStream stream) throws IOException {
        try(InputStream in=stream; ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buf=new byte[8192]; int n;
            while((n=in.read(buf))!=-1){if(out.size()+n>MAX)throw new IOException("文件过大");out.write(buf,0,n);}
            return new String(out.toByteArray(),StandardCharsets.UTF_8);
        }
    }
    private synchronized String getState(){try{return read(state.openRead());}catch(Exception e){return "null";}}
    private synchronized boolean putState(String value){
        FileOutputStream out=null;
        try {byte[] bytes=value.getBytes(StandardCharsets.UTF_8);if(bytes.length>MAX)return false;
            JSONObject obj=new JSONObject(value);if(obj.optJSONObject("progress")==null)return false;
            out=state.startWrite();out.write(bytes);state.finishWrite(out);return true;
        }catch(Exception e){if(out!=null)state.failWrite(out);return false;}
    }
    private class Bridge {
        @JavascriptInterface public String getState(){return MainActivity.this.getState();}
        @JavascriptInterface public boolean saveState(String s){return putState(s);}
        @JavascriptInterface public void speak(String s){runOnUiThread(()->{
            if(ready)tts.speak(s,TextToSpeech.QUEUE_FLUSH,null,"word");
            else toast("请在手机系统设置中安装或启用英语语音引擎");
        });}
        @JavascriptInterface public void exportJson(String name,String json){runOnUiThread(()->{
            if(json.length()>MAX){toast("文件过大");return;}
            pendingExport=json;
            Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/json");
            i.putExtra(Intent.EXTRA_TITLE,name.equals("deck")?"kaijici-deck.json":"kaijici-progress.json");
            try{startActivityForResult(i,EXPORT);}catch(Exception e){pendingExport=null;toast("无法打开文件选择器");}
        });}
        @JavascriptInterface public void restore(){runOnUiThread(()->{
            Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
            try{startActivityForResult(i,RESTORE);}catch(Exception e){toast("无法打开文件选择器");}
        });}
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==CHOOSE){if(picker!=null){picker.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(result,data));picker=null;}return;}
        if(result!=RESULT_OK || data==null || data.getData()==null){if(request==EXPORT)pendingExport=null;return;}
        Uri uri=data.getData();
        if(request==EXPORT){
            try(OutputStream out=getContentResolver().openOutputStream(uri,"w")){
                if(out==null || pendingExport==null)throw new IOException();
                out.write(pendingExport.getBytes(StandardCharsets.UTF_8));toast("已导出");
            }catch(Exception e){toast("导出失败");}finally{pendingExport=null;}
        } else if(request==RESTORE){
            try{
                String json=read(getContentResolver().openInputStream(uri));
                JSONObject o=new JSONObject(json);
                if(o.optJSONObject("progress")==null)throw new IOException();
                new AlertDialog.Builder(this).setTitle("恢复学习进度？").setMessage("这将替换手机当前的学习记录。请先备份。")
                    .setNegativeButton("取消",null).setPositiveButton("恢复",(d,w)->{
                        if(putState(json)){web.loadUrl(HOME);toast("已恢复");}else toast("恢复失败");
                    }).show();
            }catch(Exception e){toast("请选择开机词的 progress.json 备份");}
        }
    }
    @Override protected void onPause(){super.onPause();if(tts!=null)tts.stop();}
    @Override protected void onDestroy(){if(tts!=null)tts.shutdown();if(web!=null){web.removeJavascriptInterface("AndroidStudy");web.destroy();}super.onDestroy();}
}
