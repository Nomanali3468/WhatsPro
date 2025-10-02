package com.wizdom13.boostify.stores;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

import com.wizdom13.boostify.common.IntentActions;
import com.wizdom13.boostify.stores.ScheduleStore;

import org.json.*;
import java.util.*;

public final class ScheduleStoreAdapter {
    private ScheduleStoreAdapter() {}
    
    public static final class Item {
        private final String id,target,message,uri,mime,name; 
        private final long at; 
        private final int requestCode;

        public Item(String id,String target,String message,String uri,String mime,long at,int requestCode,String name){
            this.id=id;
            this.target=target;
            this.message=message;
            this.uri=uri;
            this.mime=mime;
            this.at=at;
            this.requestCode=requestCode;
            this.name = name;
        }

        public String getId(){return id;} 
        public String getTarget(){return target;}
        public String getMessage(){return message;} 
        public String getUri(){return uri;}
        public String getMime(){return mime;} 
        public long getAt(){return at;} 
        public int getRequestCode(){return requestCode;}
        public String getName(){ return name; }        
    }

    public static List<Item> list(Context ctx){
        JSONArray arr = ScheduleStore.getAll(ctx);
        if (arr == null || arr.length() == 0) return Collections.emptyList();

        final long now = System.currentTimeMillis();
        final long GRACE_MS = 5_000L; // small buffer to avoid race right at fire time

        ArrayList<Item> out = new ArrayList<>(arr.length());
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;

            int idInt = o.optInt("id", 0);
            if (idInt <= 0) continue;

            long at = o.optLong("at", 0L);

            if (at > 0L && at < (now - GRACE_MS)) {
                try { ScheduleStore.remove(ctx, idInt); } catch (Throwable ignore) {}
                continue;
            }

            String tgt = o.optString("jid", o.optString("number", ""));
            if (tgt.isEmpty()) continue;

            String msg  = o.optString("msg", null);
            String uri  = o.optString("uri", null);
            String mime = o.optString("mime", null);
            int rc      = o.optInt("requestCode", idInt);
            String name  = o.optString("name", null);

            out.add(new Item(String.valueOf(idInt), tgt, msg, uri, mime, at, rc, name));
        }
        return out;
    }

    public static void delete(Context ctx, String id){
        try{ ScheduleStore.remove(ctx, Integer.parseInt(id)); }catch(Exception ignore){}
    }

    public static void cancelAlarm(Context ctx, Item it){
        if (it == null) return;
        int rc = it.getRequestCode() != 0 ? it.getRequestCode() : safe(it.getId());
        if (rc == 0) return;
        Intent i = new Intent(IntentActions.ACTION_MESSAGE_SENT);
        PendingIntent pi = PendingIntent.getBroadcast(ctx, rc, i,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am != null) am.cancel(pi);
    }

    private static int safe(String s){ try{return Integer.parseInt(s);}catch(Exception e){return 0;} }
}
