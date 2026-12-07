package com.pmdeveloper.qbill;

import android.content.Context;
import android.content.SharedPreferences;

import com.pmdeveloper.qbill.BillModels.BillItem;
import com.pmdeveloper.qbill.BillModels.BillSession;
import com.pmdeveloper.qbill.BillModels.Diner;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Offline JSON persistence for bill splitting sessions & saved default PromptPay ID.
 */
public final class BillRepository {
    private static final String FILE_NAME = "qbill_sessions.json";
    private static final String PREFS = "qbill_user_prefs";
    private static final String KEY_PROMPTPAY = "default_promptpay_id";

    private final Context appCtx;
    private final File file;

    public BillRepository(Context ctx) {
        this.appCtx = ctx.getApplicationContext();
        this.file = new File(this.appCtx.getFilesDir(), FILE_NAME);
    }

    public String getSavedPromptPayId() {
        return appCtx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_PROMPTPAY, "");
    }

    public void saveDefaultPromptPayId(String id) {
        appCtx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putString(KEY_PROMPTPAY, id == null ? "" : id.trim()).apply();
    }

    public synchronized List<BillSession> loadAll() {
        List<BillSession> list = new ArrayList<>();
        if (!file.exists()) return list;
        try {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            try (FileInputStream fis = new FileInputStream(file)) {
                byte[] buf = new byte[8192];
                int n;
                while ((n = fis.read(buf)) > 0) bos.write(buf, 0, n);
            }
            JSONArray arr = new JSONArray(bos.toString(StandardCharsets.UTF_8.name()));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                BillSession s = new BillSession();
                s.id = o.optString("id", s.id);
                s.restaurantName = o.optString("restaurantName", "Dining Bill");
                s.serviceChargePct = o.optDouble("serviceChargePct", 10.0);
                s.vatPct = o.optDouble("vatPct", 7.0);
                s.vatIncluded = o.optBoolean("vatIncluded", false);
                s.discount = o.optDouble("discount", 0.0);
                s.promptPayId = o.optString("promptPayId", "");
                s.updatedAt = o.optLong("updatedAt", System.currentTimeMillis());

                JSONArray da = o.optJSONArray("diners");
                if (da != null) {
                    for (int j = 0; j < da.length(); j++) {
                        JSONObject dobj = da.getJSONObject(j);
                        s.diners.add(new Diner(
                                dobj.optString("id", ""),
                                dobj.optString("name", "Friend"),
                                dobj.optBoolean("paid", false)
                        ));
                    }
                }
                JSONArray ia = o.optJSONArray("items");
                if (ia != null) {
                    for (int j = 0; j < ia.length(); j++) {
                        JSONObject iobj = ia.getJSONObject(j);
                        BillItem it = new BillItem(
                                iobj.optString("id", ""),
                                iobj.optString("name", "Item"),
                                iobj.optInt("qty", 1),
                                iobj.optDouble("lineTotal", 0.0)
                        );
                        JSONArray aa = iobj.optJSONArray("assigned");
                        if (aa != null) {
                            for (int k = 0; k < aa.length(); k++) it.assignedDinerIds.add(aa.getString(k));
                        }
                        s.items.add(it);
                    }
                }
                list.add(s);
            }
        } catch (Throwable ignored) {}
        return list;
    }

    public synchronized void saveAll(List<BillSession> sessions) {
        try {
            JSONArray arr = new JSONArray();
            if (sessions != null) {
                int max = Math.min(sessions.size(), 40);
                for (int i = 0; i < max; i++) {
                    BillSession s = sessions.get(i);
                    JSONObject o = new JSONObject();
                    o.put("id", s.id);
                    o.put("restaurantName", s.restaurantName);
                    o.put("serviceChargePct", s.serviceChargePct);
                    o.put("vatPct", s.vatPct);
                    o.put("vatIncluded", s.vatIncluded);
                    o.put("discount", s.discount);
                    o.put("promptPayId", s.promptPayId);
                    o.put("updatedAt", s.updatedAt);

                    JSONArray da = new JSONArray();
                    for (Diner d : s.diners) {
                        JSONObject dobj = new JSONObject();
                        dobj.put("id", d.id);
                        dobj.put("name", d.name);
                        dobj.put("paid", d.paid);
                        da.put(dobj);
                    }
                    o.put("diners", da);

                    JSONArray ia = new JSONArray();
                    for (BillItem it : s.items) {
                        JSONObject iobj = new JSONObject();
                        iobj.put("id", it.id);
                        iobj.put("name", it.name);
                        iobj.put("qty", it.qty);
                        iobj.put("lineTotal", it.lineTotal);
                        JSONArray aa = new JSONArray();
                        for (String did : it.assignedDinerIds) aa.put(did);
                        iobj.put("assigned", aa);
                        ia.put(iobj);
                    }
                    o.put("items", ia);
                    arr.put(o);
                }
            }
            try (FileOutputStream fos = new FileOutputStream(file)) {
                fos.write(arr.toString().getBytes(StandardCharsets.UTF_8));
                fos.flush();
            }
        } catch (Throwable ignored) {}
    }

    public synchronized void upsert(BillSession session) {
        if (session == null) return;
        session.updatedAt = System.currentTimeMillis();
        if (session.promptPayId != null && !session.promptPayId.trim().isEmpty()) {
            saveDefaultPromptPayId(session.promptPayId);
        }
        List<BillSession> all = loadAll();
        all.removeIf(s -> s.id.equals(session.id));
        all.add(0, session);
        saveAll(all);
    }

    public synchronized void deleteById(String id) {
        if (id == null) return;
        List<BillSession> all = loadAll();
        all.removeIf(s -> s.id.equals(id));
        saveAll(all);
    }
}
