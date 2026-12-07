package com.pmdeveloper.qbill;

import android.app.Activity;
import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.PorterDuff;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.pmdeveloper.qbill.BillCanvasViews.AuroraBistroBackdropView;
import com.pmdeveloper.qbill.BillCore.ParsedReceipt;
import com.pmdeveloper.qbill.BillModels.BillItem;
import com.pmdeveloper.qbill.BillModels.BillSession;
import com.pmdeveloper.qbill.BillModels.Diner;
import com.pmdeveloper.qbill.BillModels.DinerShare;
import com.pmdeveloper.qbill.BillModels.SplitResult;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * QBill — Offline AI Receipt Bill Splitter & PromptPay QR Studio (2.5D Satin Slab Liquid Glass UI).
 */
public class MainActivity extends Activity implements ProEntitlementManager.Listener {
    private static final int REQ_PICK_IMAGE = 2001;
    private static final int REQ_TAKE_PHOTO = 2002;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();

    private BillOcrEngine ocrEngine;
    private BillRepository repo;
    private ProEntitlementManager billing;
    private AdMobRewardedManager adMob;

    private BillSession currentSession;
    private SplitResult currentSplit;
    private int activeTab = 0; // 0 = Items, 1 = People, 2 = Pay QR
    private int selectedQrTargetIdx = -1; // -1 = Whole Bill, >=0 = Diner index
    private Uri pendingCameraUri;
    private volatile boolean scanning = false;

    private FrameLayout rootFrame;
    private LinearLayout mainColumn;
    private TextView creditsPill;
    private TextView heroTitleTv;
    private TextView heroTotalTv;
    private TextView scChip;
    private TextView vatChip;
    private ProgressBar scanProgress;
    private TextView statusTv;
    private LinearLayout tabStrip;
    private FrameLayout tabContentHolder;
    private ImageView qrImageView;
    private TextView qrAmountHintTv;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
        }

        ocrEngine = new BillOcrEngine(this);
        repo = new BillRepository(this);
        billing = new ProEntitlementManager(this, this);
        adMob = new AdMobRewardedManager(this);

        List<BillSession> all = repo.loadAll();
        currentSession = all.isEmpty() ? createDefaultSession() : all.get(0);
        if (currentSession.diners.isEmpty()) ensureDefaultDiners(currentSession);
        if (currentSession.promptPayId.isEmpty()) currentSession.promptPayId = repo.getSavedPromptPayId();
        recalcSplit();

        rootFrame = new FrameLayout(this);
        setContentView(rootFrame);
        buildUi();
        handleIncomingIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIncomingIntent(intent);
    }

    private void handleIncomingIntent(Intent intent) {
        if (intent != null && Intent.ACTION_SEND.equals(intent.getAction())) {
            Uri uri = intent.getParcelableExtra(Intent.EXTRA_STREAM);
            if (uri != null) runReceiptScan(uri);
        }
    }

    private BillSession createDefaultSession() {
        BillSession s = new BillSession();
        s.restaurantName = AppLang.t(this, "Dining Bill");
        s.promptPayId = repo.getSavedPromptPayId();
        ensureDefaultDiners(s);
        return s;
    }

    private void ensureDefaultDiners(BillSession s) {
        if (s.diners.isEmpty()) {
            s.diners.add(new Diner("me", AppLang.t(this, "Me"), true));
            s.diners.add(new Diner("f1", AppLang.tf(this, "Friend %d", 1), false));
        }
    }

    private void recalcSplit() {
        currentSplit = BillCore.calculateShares(currentSession);
    }

    private boolean isPro() {
        return ProEntitlementManager.isPro(this);
    }

    private void applySystemBarTheme(boolean light) {
        Window w = getWindow();
        w.setStatusBarColor(Color.TRANSPARENT);
        w.setNavigationBarColor(Color.TRANSPARENT);
        if (Build.VERSION.SDK_INT >= 23) {
            int flags = w.getDecorView().getSystemUiVisibility();
            if (light) flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            else flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            w.getDecorView().setSystemUiVisibility(flags);
        }
    }

    private void buildUi() {
        boolean light = BillTheme.isLight(this);
        applySystemBarTheme(light);
        rootFrame.removeAllViews();

        rootFrame.addView(new AuroraBistroBackdropView(this, light), new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        mainColumn = new LinearLayout(this);
        mainColumn.setOrientation(LinearLayout.VERTICAL);
        mainColumn.setClipChildren(false);
        mainColumn.setClipToPadding(false);
        final int padH = dp(14);
        mainColumn.setPadding(padH, dp(36), padH, dp(14));
        mainColumn.setOnApplyWindowInsetsListener((v, insets) -> {
            int top = insets.getSystemWindowInsetTop();
            int bot = insets.getSystemWindowInsetBottom();
            v.setPadding(padH, Math.max(dp(12), top + dp(8)), padH, Math.max(dp(12), bot + dp(10)));
            return insets;
        });
        rootFrame.addView(mainColumn, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        mainColumn.addView(buildTopHeader(light));
        mainColumn.addView(buildHeroSummaryCard(light));
        mainColumn.addView(buildSegmentedTabs(light));

        tabContentHolder = new FrameLayout(this);
        tabContentHolder.setClipChildren(false);
        tabContentHolder.setClipToPadding(false);
        LinearLayout.LayoutParams hLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        hLp.topMargin = dp(8);
        mainColumn.addView(tabContentHolder, hLp);

        renderActiveTab();
    }

    private View buildTopHeader(boolean light) {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setClipChildren(false);
        bar.setClipToPadding(false);
        LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        barLp.bottomMargin = dp(10);
        bar.setLayoutParams(barLp);

        ImageView logo = new ImageView(this);
        int logoRes = getResources().getIdentifier("ic_app_logo_3d", "drawable", getPackageName());
        if (logoRes != 0) logo.setImageResource(logoRes);
        else logo.setImageResource(R.drawable.ic_qr);
        logo.setScaleType(ImageView.ScaleType.CENTER_CROP);
        logo.setClipToOutline(true);
        logo.setOutlineProvider(roundedOutline(10));
        LinearLayout.LayoutParams logoLp = new LinearLayout.LayoutParams(dp(36), dp(36));
        logoLp.rightMargin = dp(10);
        bar.addView(logo, logoLp);

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        TextView tvTitle = new TextView(this);
        tvTitle.setText("QBill");
        tvTitle.setTextSize(19f);
        tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
        tvTitle.setTextColor(BillTheme.textPrimary(light));
        titleCol.addView(tvTitle);

        TextView tvSub = new TextView(this);
        tvSub.setText(AppLang.t(this, "Offline AI"));
        tvSub.setTextSize(11f);
        tvSub.setTextColor(BillTheme.primary(light));
        tvSub.setTypeface(Typeface.DEFAULT_BOLD);
        titleCol.addView(tvSub);
        bar.addView(titleCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        creditsPill = new TextView(this);
        creditsPill.setPadding(dp(12), dp(7), dp(12), dp(7));
        creditsPill.setTextSize(11.5f);
        creditsPill.setTypeface(Typeface.DEFAULT_BOLD);
        creditsPill.setOnClickListener(v -> showPaywallOrRewardDialog());
        BillTheme.attachPressScale(creditsPill);
        updateCreditsPill(light);
        LinearLayout.LayoutParams pillLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pillLp.rightMargin = dp(8);
        bar.addView(creditsPill, pillLp);

        FrameLayout menuBtn = new FrameLayout(this);
        menuBtn.setBackground(BillTheme.mutedPill(this, 16, light));
        BillTheme.applyButtonDepth(menuBtn, false, light);
        BillTheme.attachPressScale(menuBtn);
        menuBtn.setContentDescription(AppLang.t(this, "Menu"));
        ImageView menuIv = new ImageView(this);
        menuIv.setImageResource(R.drawable.ic_menu);
        menuIv.setColorFilter(BillTheme.textPrimary(light), PorterDuff.Mode.SRC_IN);
        menuBtn.addView(menuIv, new FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER));
        menuBtn.setOnClickListener(v -> showMenuDialog());
        bar.addView(menuBtn, new LinearLayout.LayoutParams(dp(44), dp(44)));
        return bar;
    }

    private void updateCreditsPill(boolean light) {
        if (creditsPill == null) return;
        if (isPro()) {
            creditsPill.setText(AppLang.t(this, "PRO"));
            creditsPill.setTextColor(Color.WHITE);
            creditsPill.setBackground(BillTheme.luminousPill(this, 18));
            BillTheme.applyButtonDepth(creditsPill, true, light);
        } else {
            int left = DailyQuotaManager.getRemaining(this, false);
            creditsPill.setText(AppLang.tf(this, "Free: %d scans", left));
            creditsPill.setTextColor(BillTheme.textPrimary(light));
            creditsPill.setBackground(BillTheme.mutedPill(this, 18, light));
            BillTheme.applyButtonDepth(creditsPill, false, light);
        }
    }

    private View buildHeroSummaryCard(boolean light) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setClipChildren(false);
        card.setClipToPadding(false);
        card.setPadding(dp(14), dp(14), dp(14), dp(14));
        BillTheme.applyGlassDepth(card, 24, light, 10);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.bottomMargin = dp(10);
        card.setLayoutParams(clp);

        // Top row: Editable Restaurant Name + New Bill button
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        heroTitleTv = new TextView(this);
        heroTitleTv.setText(currentSession.restaurantName);
        heroTitleTv.setTextSize(15f);
        heroTitleTv.setTypeface(Typeface.DEFAULT_BOLD);
        heroTitleTv.setTextColor(BillTheme.textPrimary(light));
        heroTitleTv.setSingleLine(true);
        heroTitleTv.setEllipsize(TextUtils.TruncateAt.END);
        heroTitleTv.setOnClickListener(v -> showEditTitleDialog());
        top.addView(heroTitleTv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView newBillChip = makeChoiceChip(AppLang.t(this, "New Bill"), false, light);
        newBillChip.setOnClickListener(v -> {
            currentSession = createDefaultSession();
            selectedQrTargetIdx = -1;
            recalcSplit();
            repo.upsert(currentSession);
            refreshHeroValues(light);
            renderActiveTab();
        });
        top.addView(newBillChip, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(34)));
        card.addView(top);

        // Big Grand Total + SC/VAT Pills
        LinearLayout totRow = new LinearLayout(this);
        totRow.setOrientation(LinearLayout.HORIZONTAL);
        totRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams trLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        trLp.topMargin = dp(6);
        card.addView(totRow, trLp);

        heroTotalTv = new TextView(this);
        heroTotalTv.setTextSize(30f);
        heroTotalTv.setTypeface(Typeface.DEFAULT_BOLD);
        heroTotalTv.setTextColor(BillTheme.textPrimary(light));
        totRow.addView(heroTotalTv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        scChip = makeChoiceChip("SC 10%", currentSession.serviceChargePct > 0, light);
        scChip.setOnClickListener(v -> {
            currentSession.serviceChargePct = currentSession.serviceChargePct > 0 ? 0.0 : 10.0;
            recalcSplit();
            repo.upsert(currentSession);
            refreshHeroValues(light);
            renderActiveTab();
        });
        LinearLayout.LayoutParams scLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(34));
        scLp.rightMargin = dp(6);
        totRow.addView(scChip, scLp);

        vatChip = makeChoiceChip("VAT 7%", !currentSession.vatIncluded && currentSession.vatPct > 0, light);
        vatChip.setOnClickListener(v -> {
            if (currentSession.vatPct > 0 && !currentSession.vatIncluded) {
                currentSession.vatPct = 0.0;
            } else {
                currentSession.vatIncluded = false;
                currentSession.vatPct = 7.0;
            }
            recalcSplit();
            repo.upsert(currentSession);
            refreshHeroValues(light);
            renderActiveTab();
        });
        totRow.addView(vatChip, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(34)));

        scanProgress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        scanProgress.setIndeterminate(true);
        scanProgress.setVisibility(View.GONE);
        LinearLayout.LayoutParams pbLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(4));
        pbLp.topMargin = dp(6);
        card.addView(scanProgress, pbLp);

        statusTv = new TextView(this);
        statusTv.setTextSize(12f);
        statusTv.setTextColor(BillTheme.textMuted(light));
        statusTv.setVisibility(View.GONE);
        card.addView(statusTv);

        // 2 primary sleek 2.5D CTA buttons
        LinearLayout ctaRow = new LinearLayout(this);
        ctaRow.setOrientation(LinearLayout.HORIZONTAL);
        ctaRow.setClipChildren(false);
        ctaRow.setClipToPadding(false);
        LinearLayout.LayoutParams ctaLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ctaLp.topMargin = dp(10);
        card.addView(ctaRow, ctaLp);

        LinearLayout scanBtn = create25DPillButton(AppLang.t(this, "Scan Bill"), R.drawable.ic_camera, true, light);
        scanBtn.setOnClickListener(v -> showPickOrCameraDialog());
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(0, dp(48), 1f);
        sLp.rightMargin = dp(8);
        ctaRow.addView(scanBtn, sLp);

        LinearLayout addBtn = create25DPillButton(AppLang.t(this, "Add Item"), R.drawable.ic_plus, false, light);
        addBtn.setOnClickListener(v -> showEditItemDialog(-1));
        ctaRow.addView(addBtn, new LinearLayout.LayoutParams(0, dp(48), 1f));

        refreshHeroValues(light);
        return card;
    }

    private void refreshHeroValues(boolean light) {
        if (heroTitleTv != null) heroTitleTv.setText(currentSession.restaurantName);
        if (heroTotalTv != null) {
            heroTotalTv.setText(String.format(Locale.US, "฿%,.2f", currentSplit.grandTotal));
        }
        if (scChip != null) styleChoiceChip(scChip, currentSession.serviceChargePct > 0, light);
        if (vatChip != null) styleChoiceChip(vatChip, !currentSession.vatIncluded && currentSession.vatPct > 0, light);
    }

    private View buildSegmentedTabs(boolean light) {
        tabStrip = new LinearLayout(this);
        tabStrip.setOrientation(LinearLayout.HORIZONTAL);
        tabStrip.setClipChildren(false);
        tabStrip.setClipToPadding(false);
        tabStrip.setPadding(dp(4), dp(4), dp(4), dp(4));
        BillTheme.applyGlassDepth(tabStrip, 22, light, 8);

        String[] labels = new String[]{
                AppLang.t(this, "Items"),
                AppLang.t(this, "People"),
                AppLang.t(this, "Pay QR")
        };
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            TextView tv = new TextView(this);
            tv.setText(labels[i]);
            tv.setGravity(Gravity.CENTER);
            tv.setTextSize(13f);
            tv.setTypeface(Typeface.DEFAULT_BOLD);
            tv.setPadding(dp(8), dp(9), dp(8), dp(9));
            BillTheme.attachPressScale(tv);
            tv.setOnClickListener(v -> {
                if (activeTab != idx) {
                    activeTab = idx;
                    updateTabVisuals(light);
                    renderActiveTab();
                }
            });
            tabStrip.addView(tv, new LinearLayout.LayoutParams(0, dp(42), 1f));
        }
        updateTabVisuals(light);
        return tabStrip;
    }

    private void updateTabVisuals(boolean light) {
        if (tabStrip == null) return;
        for (int i = 0; i < tabStrip.getChildCount(); i++) {
            TextView tv = (TextView) tabStrip.getChildAt(i);
            boolean active = (i == activeTab);
            if (active) {
                tv.setBackground(BillTheme.luminousPill(this, 18));
                tv.setTextColor(Color.WHITE);
                BillTheme.applyButtonDepth(tv, true, light);
            } else {
                tv.setBackground(null);
                tv.setTextColor(BillTheme.textMuted(light));
                tv.setElevation(0f);
            }
        }
    }

    private void renderActiveTab() {
        boolean light = BillTheme.isLight(this);
        tabContentHolder.removeAllViews();
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        sv.setClipChildren(false);
        sv.setClipToPadding(false);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setClipChildren(false);
        body.setClipToPadding(false);
        body.setPadding(0, dp(2), 0, dp(12));
        sv.addView(body, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        tabContentHolder.addView(sv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        if (activeTab == 0) renderItemsTab(body, light);
        else if (activeTab == 1) renderPeopleTab(body, light);
        else renderPayQrTab(body, light);
    }

    private void renderItemsTab(LinearLayout body, boolean light) {
        if (currentSession.items.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText(AppLang.t(this, "Tap Scan Bill or Add Item"));
            empty.setTextSize(13.5f);
            empty.setTextColor(BillTheme.textMuted(light));
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(20), dp(34), dp(20), dp(34));
            BillTheme.applyGlassDepth(empty, 22, light, 8);
            body.addView(empty);
            return;
        }

        for (int i = 0; i < currentSession.items.size(); i++) {
            final int itemIdx = i;
            final BillItem item = currentSession.items.get(i);

            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setClipChildren(false);
            card.setClipToPadding(false);
            card.setPadding(dp(12), dp(10), dp(12), dp(10));
            BillTheme.applyGlassDepth(card, 20, light, 7);
            LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cLp.bottomMargin = dp(8);
            card.setLayoutParams(cLp);

            LinearLayout topRow = new LinearLayout(this);
            topRow.setOrientation(LinearLayout.HORIZONTAL);
            topRow.setGravity(Gravity.CENTER_VERTICAL);
            topRow.setOnClickListener(v -> showEditItemDialog(itemIdx));

            TextView nameTv = new TextView(this);
            nameTv.setText((item.qty > 1 ? item.qty + "x " : "") + item.name);
            nameTv.setTextSize(14f);
            nameTv.setTypeface(Typeface.DEFAULT_BOLD);
            nameTv.setTextColor(BillTheme.textPrimary(light));
            topRow.addView(nameTv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView priceTv = new TextView(this);
            priceTv.setText(String.format(Locale.US, "฿%,.2f", item.lineTotal));
            priceTv.setTextSize(14f);
            priceTv.setTypeface(Typeface.DEFAULT_BOLD);
            priceTv.setTextColor(BillTheme.primary(light));
            LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            pLp.rightMargin = dp(8);
            topRow.addView(priceTv, pLp);

            ImageView editIv = new ImageView(this);
            editIv.setImageResource(R.drawable.ic_edit);
            editIv.setColorFilter(BillTheme.textMuted(light), PorterDuff.Mode.SRC_IN);
            editIv.setOnClickListener(v -> showEditItemDialog(itemIdx));
            topRow.addView(editIv, new LinearLayout.LayoutParams(dp(18), dp(18)));
            card.addView(topRow);

            // Diner assignment strip
            HorizontalScrollView hsv = new HorizontalScrollView(this);
            hsv.setHorizontalScrollBarEnabled(false);
            hsv.setClipChildren(false);
            hsv.setClipToPadding(false);
            LinearLayout strip = new LinearLayout(this);
            strip.setOrientation(LinearLayout.HORIZONTAL);
            strip.setPadding(0, dp(6), 0, dp(2));

            boolean isAll = item.assignedDinerIds.isEmpty();
            TextView allChip = makeChoiceChip(AppLang.t(this, "All"), isAll, light);
            allChip.setOnClickListener(v -> {
                item.assignedDinerIds.clear();
                recalcSplit();
                repo.upsert(currentSession);
                refreshHeroValues(light);
                renderActiveTab();
            });
            LinearLayout.LayoutParams aLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(32));
            aLp.rightMargin = dp(6);
            strip.addView(allChip, aLp);

            for (Diner d : currentSession.diners) {
                boolean checked = item.assignedDinerIds.contains(d.id);
                TextView dc = makeChoiceChip(d.name, checked, light);
                dc.setOnClickListener(v -> {
                    if (checked) item.assignedDinerIds.remove(d.id);
                    else item.assignedDinerIds.add(d.id);
                    recalcSplit();
                    repo.upsert(currentSession);
                    refreshHeroValues(light);
                    renderActiveTab();
                });
                LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(32));
                dLp.rightMargin = dp(6);
                strip.addView(dc, dLp);
            }
            hsv.addView(strip);
            card.addView(hsv);
            body.addView(card);
        }
    }

    private void renderPeopleTab(LinearLayout body, boolean light) {
        LinearLayout addBtn = create25DPillButton(AppLang.t(this, "Add Friend"), R.drawable.ic_plus, false, light);
        addBtn.setOnClickListener(v -> showAddFriendDialog());
        LinearLayout.LayoutParams abLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
        abLp.bottomMargin = dp(10);
        body.addView(addBtn, abLp);

        for (int i = 0; i < currentSplit.shares.size(); i++) {
            final int idx = i;
            DinerShare ds = currentSplit.shares.get(i);
            Diner d = ds.diner;

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setClipChildren(false);
            row.setClipToPadding(false);
            row.setPadding(dp(14), dp(12), dp(12), dp(12));
            BillTheme.applyGlassDepth(row, 22, light, 8);
            LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rLp.bottomMargin = dp(8);
            row.setLayoutParams(rLp);

            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            TextView nameTv = new TextView(this);
            nameTv.setText(d.name);
            nameTv.setTextSize(15f);
            nameTv.setTypeface(Typeface.DEFAULT_BOLD);
            nameTv.setTextColor(BillTheme.textPrimary(light));
            col.addView(nameTv);

            TextView subTv = new TextView(this);
            subTv.setText(String.format(Locale.US, "%s ฿%,.2f • SC ฿%,.2f • VAT ฿%,.2f",
                    AppLang.t(this, "Subtotal"), ds.subtotal, ds.serviceCharge, ds.vat));
            subTv.setTextSize(11.5f);
            subTv.setTextColor(BillTheme.textMuted(light));
            col.addView(subTv);
            row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView totTv = new TextView(this);
            totTv.setText(String.format(Locale.US, "฿%,.2f", ds.total));
            totTv.setTextSize(16f);
            totTv.setTypeface(Typeface.DEFAULT_BOLD);
            totTv.setTextColor(d.paid ? BillTheme.primary(light) : BillTheme.tangerine(light));
            LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tLp.rightMargin = dp(8);
            row.addView(totTv, tLp);

            TextView paidChip = makeChoiceChip(AppLang.t(this, d.paid ? "Paid" : "Unpaid"), d.paid, light);
            paidChip.setOnClickListener(v -> {
                d.paid = !d.paid;
                repo.upsert(currentSession);
                renderActiveTab();
            });
            row.addView(paidChip, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(34)));

            if (currentSession.diners.size() > 1) {
                ImageView del = new ImageView(this);
                del.setImageResource(R.drawable.ic_close);
                del.setColorFilter(BillTheme.textMuted(light), PorterDuff.Mode.SRC_IN);
                del.setPadding(dp(8), dp(6), dp(2), dp(6));
                del.setOnClickListener(v -> {
                    currentSession.diners.remove(idx);
                    recalcSplit();
                    repo.upsert(currentSession);
                    refreshHeroValues(light);
                    renderActiveTab();
                });
                row.addView(del, new LinearLayout.LayoutParams(dp(30), dp(30)));
            }
            body.addView(row);
        }
    }

    private void renderPayQrTab(LinearLayout body, boolean light) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setClipChildren(false);
        card.setClipToPadding(false);
        card.setPadding(dp(14), dp(14), dp(14), dp(14));
        BillTheme.applyGlassDepth(card, 24, light, 8);
        body.addView(card);

        EditText ppInput = new EditText(this);
        ppInput.setHint(AppLang.t(this, "PromptPay ID (Phone 10-digit or ID 13-digit)"));
        ppInput.setText(currentSession.promptPayId);
        ppInput.setInputType(InputType.TYPE_CLASS_NUMBER);
        ppInput.setTextSize(14f);
        ppInput.setTextColor(BillTheme.textPrimary(light));
        ppInput.setBackground(BillTheme.modalInput(this, 16, light));
        ppInput.setPadding(dp(12), dp(10), dp(12), dp(10));
        card.addView(ppInput, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Amount target pills (Whole Bill or per Diner)
        HorizontalScrollView hsv = new HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        LinearLayout targetRow = new LinearLayout(this);
        targetRow.setOrientation(LinearLayout.HORIZONTAL);
        targetRow.setPadding(0, dp(10), 0, dp(8));

        TextView allChip = makeChoiceChip(AppLang.t(this, "Whole Bill"), selectedQrTargetIdx < 0, light);
        allChip.setOnClickListener(v -> {
            selectedQrTargetIdx = -1;
            renderActiveTab();
        });
        LinearLayout.LayoutParams wcLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(34));
        wcLp.rightMargin = dp(6);
        targetRow.addView(allChip, wcLp);

        for (int i = 0; i < currentSplit.shares.size(); i++) {
            final int idx = i;
            DinerShare ds = currentSplit.shares.get(i);
            TextView dc = makeChoiceChip(ds.diner.name + " ฿" + String.format(Locale.US, "%.0f", ds.total), selectedQrTargetIdx == idx, light);
            dc.setOnClickListener(v -> {
                selectedQrTargetIdx = idx;
                renderActiveTab();
            });
            LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(34));
            dLp.rightMargin = dp(6);
            targetRow.addView(dc, dLp);
        }
        hsv.addView(targetRow);
        card.addView(hsv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        qrImageView = new ImageView(this);
        qrImageView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams qrLp = new LinearLayout.LayoutParams(dp(170), dp(170));
        qrLp.topMargin = dp(4);
        card.addView(qrImageView, qrLp);

        qrAmountHintTv = new TextView(this);
        qrAmountHintTv.setTextSize(12.5f);
        qrAmountHintTv.setGravity(Gravity.CENTER);
        qrAmountHintTv.setTextColor(BillTheme.textMuted(light));
        LinearLayout.LayoutParams qhLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        qhLp.topMargin = dp(6);
        qhLp.bottomMargin = dp(10);
        card.addView(qrAmountHintTv, qhLp);

        refreshQrPreview();
        ppInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                currentSession.promptPayId = s.toString().trim();
                repo.upsert(currentSession);
                refreshQrPreview();
            }
        });

        LinearLayout row1 = new LinearLayout(this);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        row1.setClipChildren(false);
        row1.setClipToPadding(false);
        LinearLayout shareBtn = create25DPillButton(AppLang.t(this, "Share LINE Card PNG"), R.drawable.ic_share, true, light);
        shareBtn.setOnClickListener(v -> shareOrSaveCard(true));
        LinearLayout.LayoutParams s1 = new LinearLayout.LayoutParams(0, dp(46), 1f);
        s1.rightMargin = dp(8);
        row1.addView(shareBtn, s1);

        LinearLayout saveBtn = create25DPillButton(AppLang.t(this, "Save Card PNG"), R.drawable.ic_save, false, light);
        saveBtn.setOnClickListener(v -> shareOrSaveCard(false));
        row1.addView(saveBtn, new LinearLayout.LayoutParams(0, dp(46), 1f));
        card.addView(row1, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout copyBtn = create25DPillButton(AppLang.t(this, "Copy LINE Summary"), R.drawable.ic_text, false, light);
        copyBtn.setOnClickListener(v -> copySummaryToClipboard());
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
        cLp.topMargin = dp(8);
        card.addView(copyBtn, cLp);
    }

    private double getSelectedQrAmount() {
        if (selectedQrTargetIdx >= 0 && selectedQrTargetIdx < currentSplit.shares.size()) {
            return currentSplit.shares.get(selectedQrTargetIdx).total;
        }
        return currentSplit.grandTotal;
    }

    private String getSelectedQrLabel() {
        if (selectedQrTargetIdx >= 0 && selectedQrTargetIdx < currentSplit.shares.size()) {
            return currentSplit.shares.get(selectedQrTargetIdx).diner.name;
        }
        return AppLang.t(this, "Whole Bill");
    }

    private void refreshQrPreview() {
        if (qrImageView == null || qrAmountHintTv == null) return;
        double amt = getSelectedQrAmount();
        String payload = PromptPayQr.buildPayload(currentSession.promptPayId, amt);
        if (payload.isEmpty()) {
            qrImageView.setImageBitmap(null);
            qrImageView.setVisibility(View.GONE);
            qrAmountHintTv.setText(AppLang.t(this, "Enter PromptPay ID above to generate QR"));
        } else {
            Bitmap bmp = QrAndCardExporter.renderQrBitmap(payload, dp(170));
            qrImageView.setImageBitmap(bmp);
            qrImageView.setVisibility(bmp != null ? View.VISIBLE : View.GONE);
            qrAmountHintTv.setText(String.format(Locale.US, "%s: ฿%,.2f", getSelectedQrLabel(), amt));
        }
    }

    private void showPickOrCameraDialog() {
        if (!DailyQuotaManager.canScan(this, isPro())) {
            showPaywallOrRewardDialog();
            return;
        }
        boolean light = BillTheme.isLight(this);
        Dialog dlg = createGlassDialog(light);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(16), dp(16), dp(16));
        box.setBackground(BillTheme.modalSurface(this, 26, light));

        TextView hdr = new TextView(this);
        hdr.setText(AppLang.t(this, "Choose Receipt Photo"));
        hdr.setTextSize(17f);
        hdr.setTypeface(Typeface.DEFAULT_BOLD);
        hdr.setTextColor(BillTheme.textPrimary(light));
        hdr.setPadding(dp(4), dp(2), dp(4), dp(12));
        box.addView(hdr);

        LinearLayout camBtn = create25DPillButton(AppLang.t(this, "Take Receipt Photo"), R.drawable.ic_camera, true, light);
        camBtn.setOnClickListener(v -> { dlg.dismiss(); launchCamera(); });
        LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48));
        l1.bottomMargin = dp(8);
        box.addView(camBtn, l1);

        LinearLayout galBtn = create25DPillButton(AppLang.t(this, "Pick From Gallery"), R.drawable.ic_photo, false, light);
        galBtn.setOnClickListener(v -> { dlg.dismiss(); launchGallery(); });
        box.addView(galBtn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48)));

        dlg.setContentView(box);
        dlg.show();
    }

    private void launchGallery() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("image/*");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivityForResult(intent, REQ_PICK_IMAGE);
    }

    private void launchCamera() {
        try {
            File out = new File(BillShareProvider.getSharedDir(this), "receipt_" + System.currentTimeMillis() + ".jpg");
            pendingCameraUri = BillShareProvider.getUriForFile(out);
            Intent cam = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
            cam.putExtra(MediaStore.EXTRA_OUTPUT, pendingCameraUri);
            cam.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivityForResult(cam, REQ_TAKE_PHOTO);
        } catch (Throwable t) {
            launchGallery();
        }
    }

    @Override
    protected void onActivityResult(int reqCode, int resCode, Intent data) {
        super.onActivityResult(reqCode, resCode, data);
        if (resCode != RESULT_OK) return;
        if (reqCode == REQ_PICK_IMAGE && data != null && data.getData() != null) {
            runReceiptScan(data.getData());
        } else if (reqCode == REQ_TAKE_PHOTO && pendingCameraUri != null) {
            runReceiptScan(pendingCameraUri);
        }
    }

    private void runReceiptScan(Uri uri) {
        if (scanning) return;
        if (!DailyQuotaManager.canScan(this, isPro())) {
            showPaywallOrRewardDialog();
            return;
        }
        scanning = true;
        setStatusBusy(true, AppLang.t(this, "Scanning receipt offline..."));
        worker.execute(() -> {
            try {
                String raw = ocrEngine.scanReceiptUri(uri);
                ParsedReceipt parsed = BillCore.parseReceiptText(raw);
                mainHandler.post(() -> {
                    scanning = false;
                    setStatusBusy(false, "");
                    if (parsed.items.isEmpty()) {
                        toast(AppLang.t(this, "No prices detected — add items manually"));
                        return;
                    }
                    DailyQuotaManager.consumeOne(this, isPro());
                    if (!parsed.restaurantName.isEmpty()) currentSession.restaurantName = parsed.restaurantName;
                    if (parsed.serviceChargePct > 0) currentSession.serviceChargePct = parsed.serviceChargePct;
                    if (parsed.vatPct > 0 || parsed.vatIncluded) {
                        currentSession.vatPct = parsed.vatPct;
                        currentSession.vatIncluded = parsed.vatIncluded;
                    }
                    currentSession.items.clear();
                    currentSession.items.addAll(parsed.items);
                    recalcSplit();
                    repo.upsert(currentSession);
                    updateCreditsPill(BillTheme.isLight(this));
                    refreshHeroValues(BillTheme.isLight(this));
                    activeTab = 0;
                    updateTabVisuals(BillTheme.isLight(this));
                    renderActiveTab();
                    toast(AppLang.tf(this, "Found %d items from receipt!", parsed.items.size()));
                });
            } catch (Throwable t) {
                mainHandler.post(() -> {
                    scanning = false;
                    setStatusBusy(false, "");
                    toast(AppLang.tf(this, "Failed: %s", t.getMessage() != null ? t.getMessage() : "error"));
                });
            }
        });
    }

    private void setStatusBusy(boolean busy, String msg) {
        if (scanProgress != null) scanProgress.setVisibility(busy ? View.VISIBLE : View.GONE);
        if (statusTv != null) {
            statusTv.setVisibility(busy && !msg.isEmpty() ? View.VISIBLE : View.GONE);
            statusTv.setText(msg);
        }
    }

    private void shareOrSaveCard(boolean share) {
        final double amt = getSelectedQrAmount();
        final String label = getSelectedQrLabel();
        final String fname = "qbill_split_" + System.currentTimeMillis() + ".png";
        worker.execute(() -> {
            try {
                File tmp = new File(BillShareProvider.getSharedDir(this), fname);
                QrAndCardExporter.exportSplitCardPng(this, currentSession, currentSplit, amt, label, tmp);
                if (share) {
                    Uri u = BillShareProvider.getUriForFile(tmp);
                    mainHandler.post(() -> {
                        Intent send = new Intent(Intent.ACTION_SEND);
                        send.setType("image/png");
                        send.putExtra(Intent.EXTRA_STREAM, u);
                        send.putExtra(Intent.EXTRA_TEXT, BillCore.formatLineSummaryText(currentSession, currentSplit, AppLang.isThai(this)));
                        send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        startActivity(Intent.createChooser(send, AppLang.t(this, "Share LINE Card PNG")));
                    });
                } else {
                    QrAndCardExporter.savePngToDownloads(this, fname, tmp);
                    mainHandler.post(() -> toast(AppLang.tf(this, "Saved to Downloads/QBill/%s", fname)));
                }
            } catch (Throwable t) {
                mainHandler.post(() -> toast(AppLang.tf(this, "Failed: %s", t.getMessage())));
            }
        });
    }

    private void copySummaryToClipboard() {
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText("QBill Split",
                    BillCore.formatLineSummaryText(currentSession, currentSplit, AppLang.isThai(this))));
            toast(AppLang.t(this, "Copied summary to clipboard"));
        }
    }

    private void showEditTitleDialog() {
        boolean light = BillTheme.isLight(this);
        Dialog dlg = createGlassDialog(light);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(18), dp(18), dp(18), dp(18));
        box.setBackground(BillTheme.modalSurface(this, 26, light));

        TextView title = new TextView(this);
        title.setText(AppLang.t(this, "Edit Bill Title"));
        title.setTextSize(17f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(BillTheme.textPrimary(light));
        box.addView(title);

        EditText et = new EditText(this);
        et.setText(currentSession.restaurantName);
        et.setHint(AppLang.t(this, "Restaurant or note"));
        et.setTextColor(BillTheme.textPrimary(light));
        et.setBackground(BillTheme.modalInput(this, 16, light));
        et.setPadding(dp(12), dp(12), dp(12), dp(12));
        LinearLayout.LayoutParams etLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        etLp.topMargin = dp(10);
        etLp.bottomMargin = dp(12);
        box.addView(et, etLp);

        LinearLayout saveBtn = create25DPillButton(AppLang.t(this, "Save"), R.drawable.ic_check, true, light);
        saveBtn.setOnClickListener(v -> {
            String next = et.getText().toString().trim();
            if (!next.isEmpty()) currentSession.restaurantName = next;
            repo.upsert(currentSession);
            dlg.dismiss();
            refreshHeroValues(light);
        });
        box.addView(saveBtn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46)));
        dlg.setContentView(box);
        dlg.show();
    }

    private void showEditItemDialog(int idx) {
        boolean light = BillTheme.isLight(this);
        final boolean isNew = (idx < 0 || idx >= currentSession.items.size());
        final BillItem item = isNew ? new BillItem(UUID.randomUUID().toString(), "", 1, 0.0) : currentSession.items.get(idx);

        Dialog dlg = createGlassDialog(light);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(18), dp(18), dp(18), dp(18));
        box.setBackground(BillTheme.modalSurface(this, 26, light));

        TextView title = new TextView(this);
        title.setText(AppLang.t(this, isNew ? "Add Menu Item" : "Edit Item"));
        title.setTextSize(17f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(BillTheme.textPrimary(light));
        box.addView(title);

        EditText nameEt = new EditText(this);
        nameEt.setHint(AppLang.t(this, "Item name"));
        nameEt.setText(item.name);
        nameEt.setTextColor(BillTheme.textPrimary(light));
        nameEt.setBackground(BillTheme.modalInput(this, 16, light));
        nameEt.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams nl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nl.topMargin = dp(10);
        box.addView(nameEt, nl);

        EditText priceEt = new EditText(this);
        priceEt.setHint(AppLang.t(this, "Price (THB)"));
        priceEt.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        priceEt.setText(item.lineTotal > 0 ? String.format(Locale.US, "%.2f", item.lineTotal) : "");
        priceEt.setTextColor(BillTheme.textPrimary(light));
        priceEt.setBackground(BillTheme.modalInput(this, 16, light));
        priceEt.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pl.topMargin = dp(8);
        pl.bottomMargin = dp(14);
        box.addView(priceEt, pl);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        if (!isNew) {
            LinearLayout delBtn = create25DPillButton(AppLang.t(this, "Delete"), R.drawable.ic_close, false, light);
            delBtn.setOnClickListener(v -> {
                currentSession.items.remove(idx);
                recalcSplit();
                repo.upsert(currentSession);
                dlg.dismiss();
                refreshHeroValues(light);
                renderActiveTab();
            });
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(0, dp(46), 1f);
            dlp.rightMargin = dp(8);
            row.addView(delBtn, dlp);
        }
        LinearLayout saveBtn = create25DPillButton(AppLang.t(this, "Save"), R.drawable.ic_check, true, light);
        saveBtn.setOnClickListener(v -> {
            String nm = nameEt.getText().toString().trim();
            double pr = 0.0;
            try { pr = Double.parseDouble(priceEt.getText().toString().trim()); } catch (Throwable ignored) {}
            if (!nm.isEmpty() && pr > 0) {
                item.name = nm;
                item.lineTotal = pr;
                if (isNew) currentSession.items.add(item);
                recalcSplit();
                repo.upsert(currentSession);
                dlg.dismiss();
                refreshHeroValues(light);
                activeTab = 0;
                updateTabVisuals(light);
                renderActiveTab();
            }
        });
        row.addView(saveBtn, new LinearLayout.LayoutParams(0, dp(46), 1f));
        box.addView(row);

        dlg.setContentView(box);
        dlg.show();
    }

    private void showAddFriendDialog() {
        boolean light = BillTheme.isLight(this);
        Dialog dlg = createGlassDialog(light);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(18), dp(18), dp(18), dp(18));
        box.setBackground(BillTheme.modalSurface(this, 26, light));

        TextView title = new TextView(this);
        title.setText(AppLang.t(this, "Add Friend"));
        title.setTextSize(17f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(BillTheme.textPrimary(light));
        box.addView(title);

        EditText et = new EditText(this);
        et.setHint(AppLang.t(this, "Friend Name"));
        et.setText(AppLang.tf(this, "Friend %d", currentSession.diners.size()));
        et.setTextColor(BillTheme.textPrimary(light));
        et.setBackground(BillTheme.modalInput(this, 16, light));
        et.setPadding(dp(12), dp(12), dp(12), dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(10);
        lp.bottomMargin = dp(12);
        box.addView(et, lp);

        LinearLayout saveBtn = create25DPillButton(AppLang.t(this, "Save"), R.drawable.ic_check, true, light);
        saveBtn.setOnClickListener(v -> {
            String nm = et.getText().toString().trim();
            if (!nm.isEmpty()) {
                currentSession.diners.add(new Diner(UUID.randomUUID().toString(), nm, false));
                recalcSplit();
                repo.upsert(currentSession);
                dlg.dismiss();
                renderActiveTab();
            }
        });
        box.addView(saveBtn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46)));
        dlg.setContentView(box);
        dlg.show();
    }

    private void showMenuDialog() {
        boolean light = BillTheme.isLight(this);
        Dialog dlg = createGlassDialog(light);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(16), dp(16), dp(16));
        box.setBackground(BillTheme.modalSurface(this, 26, light));

        TextView hdr = new TextView(this);
        hdr.setText(AppLang.t(this, "App Menu & Settings"));
        hdr.setTextSize(17f);
        hdr.setTypeface(Typeface.DEFAULT_BOLD);
        hdr.setTextColor(BillTheme.textPrimary(light));
        hdr.setPadding(dp(4), dp(2), dp(4), dp(12));
        box.addView(hdr);

        addMenuRow(box, light, AppLang.t(this, "Language: EN / TH (Switch)"), R.drawable.ic_language, () -> {
            dlg.dismiss();
            AppLang.toggleLanguage(this);
            buildUi();
        });
        addMenuRow(box, light, AppLang.t(this, "Theme: Switch Light / Dark"), R.drawable.ic_theme_moon, () -> {
            dlg.dismiss();
            BillTheme.toggleTheme(this);
            buildUi();
        });
        if (!isPro()) {
            addMenuRow(box, light, AppLang.t(this, "Watch Ad for +2 Free Scans"), R.drawable.ic_play, () -> {
                dlg.dismiss();
                launchRewardedAd();
            });
            addMenuRow(box, light, AppLang.tf(this, "Upgrade to QBill Pro (%s Lifetime)", ProEntitlementManager.getDisplayPrice(this)), R.drawable.ic_crown, () -> {
                dlg.dismiss();
                billing.launchPurchase();
            });
        }
        addMenuRow(box, light, AppLang.t(this, "Restore Purchase"), R.drawable.ic_undo, () -> {
            dlg.dismiss();
            billing.restorePurchases();
        });
        addMenuRow(box, light, AppLang.t(this, "Privacy Policy (100% On-Device)"), R.drawable.ic_shield, () -> {
            dlg.dismiss();
            toast("100% Offline QTensor OCR — receipt photos never leave device");
        });
        dlg.setContentView(box);
        dlg.show();
    }

    private void addMenuRow(LinearLayout box, boolean light, String label, int iconRes, Runnable onClick) {
        LinearLayout row = create25DPillButton(label, iconRes, false, light);
        row.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        row.setOnClickListener(v -> onClick.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48));
        lp.bottomMargin = dp(8);
        box.addView(row, lp);
    }

    private void showPaywallOrRewardDialog() {
        boolean light = BillTheme.isLight(this);
        Dialog dlg = createGlassDialog(light);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(18), dp(18), dp(18), dp(18));
        box.setBackground(BillTheme.modalSurface(this, 26, light));

        TextView title = new TextView(this);
        title.setText(AppLang.t(this, "Upgrade to QBill Pro"));
        title.setTextSize(18f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(BillTheme.textPrimary(light));
        box.addView(title);

        String price = ProEntitlementManager.getDisplayPrice(this);
        TextView desc = new TextView(this);
        desc.setText(AppLang.tf(this, "Unlimited offline AI receipt scans + custom PromptPay QR split cards forever for a single %s purchase.", price));
        desc.setTextSize(13.5f);
        desc.setTextColor(BillTheme.textMuted(light));
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.topMargin = dp(8);
        dlp.bottomMargin = dp(14);
        box.addView(desc, dlp);

        LinearLayout buyBtn = create25DPillButton(AppLang.tf(this, "Unlock Pro (%s)", price), R.drawable.ic_crown, true, light);
        buyBtn.setOnClickListener(v -> { dlg.dismiss(); billing.launchPurchase(); });
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48));
        blp.bottomMargin = dp(8);
        box.addView(buyBtn, blp);

        LinearLayout adBtn = create25DPillButton(AppLang.t(this, "Watch Ad (+2 Scans)"), R.drawable.ic_play, false, light);
        adBtn.setOnClickListener(v -> { dlg.dismiss(); launchRewardedAd(); });
        box.addView(adBtn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48)));

        dlg.setContentView(box);
        dlg.show();
    }

    private void launchRewardedAd() {
        adMob.showRewardedAd(this,
                () -> {
                    DailyQuotaManager.grantBonus(this, 2);
                    updateCreditsPill(BillTheme.isLight(this));
                    toast(AppLang.t(this, "+2 Free Scans added!"));
                },
                msg -> toast(msg));
    }

    private LinearLayout create25DPillButton(String label, int iconRes, boolean primary, boolean light) {
        LinearLayout btn = new LinearLayout(this);
        btn.setOrientation(LinearLayout.HORIZONTAL);
        btn.setGravity(Gravity.CENTER);
        btn.setPadding(dp(12), dp(8), dp(12), dp(8));
        btn.setBackground(primary ? BillTheme.luminousPill(this, 20) : BillTheme.mutedPill(this, 20, light));
        BillTheme.applyButtonDepth(btn, primary, light);
        BillTheme.attachPressScale(btn);

        ImageView iv = new ImageView(this);
        iv.setImageResource(iconRes);
        iv.setColorFilter(primary ? Color.WHITE : BillTheme.primary(light), PorterDuff.Mode.SRC_IN);
        LinearLayout.LayoutParams ivLp = new LinearLayout.LayoutParams(dp(18), dp(18));
        ivLp.rightMargin = dp(7);
        btn.addView(iv, ivLp);

        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(13f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextColor(primary ? Color.WHITE : BillTheme.textPrimary(light));
        tv.setSingleLine(true);
        btn.addView(tv);
        return btn;
    }

    private TextView makeChoiceChip(String text, boolean selected, boolean light) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setGravity(Gravity.CENTER);
        tv.setTextSize(12f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setPadding(dp(10), dp(4), dp(10), dp(4));
        tv.setSingleLine(true);
        styleChoiceChip(tv, selected, light);
        BillTheme.attachPressScale(tv);
        return tv;
    }

    private void styleChoiceChip(TextView tv, boolean selected, boolean light) {
        if (selected) {
            tv.setBackground(BillTheme.luminousPill(this, 16));
            tv.setTextColor(Color.WHITE);
            BillTheme.applyButtonDepth(tv, true, light);
        } else {
            tv.setBackground(BillTheme.mutedPill(this, 16, light));
            tv.setTextColor(BillTheme.textPrimary(light));
            BillTheme.applyButtonDepth(tv, false, light);
        }
    }

    private Dialog createGlassDialog(boolean light) {
        Dialog dlg = new Dialog(this);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            w.setDimAmount(light ? 0.40f : 0.72f);
            w.setLayout((int) (getResources().getDisplayMetrics().widthPixels * 0.90f),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        return dlg;
    }

    private ViewOutlineProvider roundedOutline(int radiusDp) {
        return new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dp(radiusDp));
            }
        };
    }

    private int dp(int v) { return BillTheme.dp(this, v); }
    private void toast(String msg) { Toast.makeText(this, msg, Toast.LENGTH_SHORT).show(); }

    @Override public void onProStateChanged(boolean isPro) {
        updateCreditsPill(BillTheme.isLight(this));
    }

    @Override public void onBillingMessage(String msg) {
        if (msg != null && !msg.isEmpty()) toast(msg);
    }

    @Override
    protected void onDestroy() {
        worker.shutdownNow();
        if (billing != null) billing.destroy();
        if (ocrEngine != null) ocrEngine.close();
        super.onDestroy();
    }
}
