package org.telegram.ui;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.Utilities;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.EditTextBoldCursor;
import org.telegram.ui.Components.LayoutHelper;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class CustomToolsActivity extends BaseFragment {

    private static final int REQUEST_CODE_PICK_VCF = 9101;

    private volatile boolean isDestroyed = false;
    private volatile boolean isRunning = false;

    private EditTextBoldCursor joinLinkInput;
    private EditTextBoldCursor joinDelayMinInput;
    private EditTextBoldCursor joinDelayMaxInput;

    private Spinner vcfAccountSpinner;
    private EditTextBoldCursor vcfDelayInput;
    private final List<Integer> spinnerAccountIds = new ArrayList<>();

    private Spinner createAccountSpinner;
    private Spinner createHistorySpinner;
    private EditTextBoldCursor createBaseNameInput;
    private EditTextBoldCursor createCountInput;
    private EditTextBoldCursor createDelayInput;

    private TextView logTextView;
    private ScrollView logScrollView;
    private final StringBuilder logBuffer = new StringBuilder();
    private final Random random = new Random();

    @Override
    public View createView(Context context) {
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.setAllowOverlayTitle(true);
        actionBar.setTitle("Custom Tools");
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1) {
                    finishFragment();
                }
            }
        });

        ScrollView rootScroll = new ScrollView(context);
        rootScroll.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundGray));
        fragmentView = rootScroll;

        LinearLayout container = new LinearLayout(context);
        container.setOrientation(LinearLayout.VERTICAL);
        int pad = AndroidUtilities.dp(12);
        container.setPadding(pad, pad, pad, pad);
        rootScroll.addView(container, LayoutHelper.createScroll(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP));

        // 1. Mass Auto-Join Group
        LinearLayout joinCard = createSectionCard(context, "1. Mass Auto-Join Group");
        joinLinkInput = createInput(context, "Link grup (t.me/+... / joinchat / @username)", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        joinCard.addView(joinLinkInput, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 42, 0, 8, 0, 6));

        LinearLayout delayRow = new LinearLayout(context);
        delayRow.setOrientation(LinearLayout.HORIZONTAL);
        joinDelayMinInput = createInput(context, "Jeda min (dtk)", InputType.TYPE_CLASS_NUMBER);
        joinDelayMinInput.setText("3");
        joinDelayMaxInput = createInput(context, "Jeda max (dtk)", InputType.TYPE_CLASS_NUMBER);
        joinDelayMaxInput.setText("8");
        delayRow.addView(joinDelayMinInput, LayoutHelper.createLinear(0, 42, 1f, 0, 0, 6, 0));
        delayRow.addView(joinDelayMaxInput, LayoutHelper.createLinear(0, 42, 1f, 6, 0, 0, 0));
        joinCard.addView(delayRow, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 0, 0, 8));

        TextView joinBtn = createActionButton(context, "Join Semua Akun");
        joinBtn.setOnClickListener(v -> startMassJoin());
        joinCard.addView(joinBtn, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 44));
        container.addView(joinCard, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 0, 0, 12));

        // 2. Import Kontak vCard (.vcf)
        LinearLayout vcfCard = createSectionCard(context, "2. Import Kontak vCard (.vcf)");
        vcfAccountSpinner = new Spinner(context);
        populateAccountSpinner(context, vcfAccountSpinner);
        vcfCard.addView(vcfAccountSpinner, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 42, 0, 8, 0, 6));

        vcfDelayInput = createInput(context, "Jeda antar batch 50 kontak (detik)", InputType.TYPE_CLASS_NUMBER);
        vcfDelayInput.setText("3");
        vcfCard.addView(vcfDelayInput, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 42, 0, 0, 0, 8));

        TextView vcfBtn = createActionButton(context, "Pilih File .vcf & Import");
        vcfBtn.setOnClickListener(v -> pickVcfFile());
        vcfCard.addView(vcfBtn, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 44));
        container.addView(vcfCard, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 0, 0, 12));

        // 3. Auto Create Group
        LinearLayout createCard = createSectionCard(context, "3. Auto Create Group");
        createAccountSpinner = new Spinner(context);
        populateAccountSpinner(context, createAccountSpinner);
        createCard.addView(createAccountSpinner, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 42, 0, 8, 0, 6));

        createHistorySpinner = new Spinner(context);
        ArrayAdapter<String> histAdapter = new ArrayAdapter<>(context, android.R.layout.simple_spinner_item,
                new String[]{"Mode Riwayat: Terlihat", "Mode Riwayat: Tersembunyi"});
        histAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        createHistorySpinner.setAdapter(histAdapter);
        createCard.addView(createHistorySpinner, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 42, 0, 0, 0, 6));

        createBaseNameInput = createInput(context, "Nama dasar grup (misal: Grup Baru)", InputType.TYPE_CLASS_TEXT);
        createCard.addView(createBaseNameInput, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 42, 0, 0, 0, 6));

        LinearLayout createRow = new LinearLayout(context);
        createRow.setOrientation(LinearLayout.HORIZONTAL);
        createCountInput = createInput(context, "Jumlah/akun", InputType.TYPE_CLASS_NUMBER);
        createCountInput.setText("1");
        createDelayInput = createInput(context, "Jeda (detik)", InputType.TYPE_CLASS_NUMBER);
        createDelayInput.setText("5");
        createRow.addView(createCountInput, LayoutHelper.createLinear(0, 42, 1f, 0, 0, 6, 0));
        createRow.addView(createDelayInput, LayoutHelper.createLinear(0, 42, 1f, 6, 0, 0, 0));
        createCard.addView(createRow, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 0, 0, 8));

        TextView createBtn = createActionButton(context, "Mulai Buat Grup");
        createBtn.setOnClickListener(v -> startAutoCreateGroups());
        createCard.addView(createBtn, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 44));
        container.addView(createCard, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, 0, 0, 12));

        // Status Log Card
        LinearLayout logCard = createSectionCard(context, "Status Log");
        logScrollView = new ScrollView(context);
        logTextView = new TextView(context);
        logTextView.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
        logTextView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12);
        logTextView.setText("Siap. Akun aktif terdeteksi: " + getActiveAccounts().size());
        logScrollView.addView(logTextView, LayoutHelper.createScroll(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP));
        logCard.addView(logScrollView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 200, 0, 8, 0, 0));
        container.addView(logCard, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));

        return fragmentView;
    }

    @Override
    public void onFragmentDestroy() {
        super.onFragmentDestroy();
        isDestroyed = true;
        isRunning = false;
    }

    private LinearLayout createSectionCard(Context context, String title) {
        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Theme.getColor(Theme.key_windowBackgroundWhite));
        bg.setCornerRadius(AndroidUtilities.dp(10));
        card.setBackground(bg);
        int p = AndroidUtilities.dp(12);
        card.setPadding(p, p, p, p);

        TextView header = new TextView(context);
        header.setText(title);
        header.setTypeface(Typeface.DEFAULT_BOLD);
        header.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
        header.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlueHeader));
        card.addView(header, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
        return card;
    }

    private EditTextBoldCursor createInput(Context context, String hint, int inputType) {
        EditTextBoldCursor edit = new EditTextBoldCursor(context);
        edit.setHint(hint);
        edit.setHintTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteHintText));
        edit.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
        edit.setCursorColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
        edit.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
        edit.setInputType(inputType);
        edit.setSingleLine(true);
        return edit;
    }

    private TextView createActionButton(Context context, String text) {
        TextView btn = new TextView(context);
        btn.setText(text);
        btn.setGravity(Gravity.CENTER);
        btn.setTypeface(Typeface.DEFAULT_BOLD);
        btn.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
        btn.setTextColor(Theme.getColor(Theme.key_featuredStickers_buttonText));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Theme.getColor(Theme.key_featuredStickers_addButton));
        bg.setCornerRadius(AndroidUtilities.dp(8));
        btn.setBackground(bg);
        return btn;
    }

    private List<Integer> getActiveAccounts() {
        List<Integer> accounts = new ArrayList<>();
        for (int a = 0; a < UserConfig.MAX_ACCOUNT_COUNT; a++) {
            if (UserConfig.getInstance(a).isClientActivated()) {
                accounts.add(a);
            }
        }
        return accounts;
    }

    private void populateAccountSpinner(Context context, Spinner spinner) {
        spinnerAccountIds.clear();
        List<String> labels = new ArrayList<>();
        spinnerAccountIds.add(-1);
        labels.add("Semua Akun Aktif");
        for (int acc : getActiveAccounts()) {
            spinnerAccountIds.add(acc);
            TLRPC.User user = UserConfig.getInstance(acc).getCurrentUser();
            String name = user != null ? ((user.first_name != null ? user.first_name : "") + " " + (user.last_name != null ? user.last_name : "")).trim() : ("Akun #" + acc);
            labels.add("Akun #" + acc + " (" + name + ")");
        }
        ArrayAdapter<String> adapter = new ArrayAdapter<>(context, android.R.layout.simple_spinner_item, labels);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
    }

    private List<Integer> getTargetAccountsFromSpinner(Spinner spinner) {
        int pos = spinner.getSelectedItemPosition();
        int selectedAcc = (pos >= 0 && pos < spinnerAccountIds.size()) ? spinnerAccountIds.get(pos) : -1;
        List<Integer> target = new ArrayList<>();
        if (selectedAcc == -1) {
            target.addAll(getActiveAccounts());
        } else {
            target.add(selectedAcc);
        }
        return target;
    }

    private void appendLog(String message) {
        AndroidUtilities.runOnUIThread(() -> {
            if (isDestroyed || logTextView == null) {
                return;
            }
            if (logBuffer.length() > 14000) {
                logBuffer.delete(0, 4000);
            }
            if (logBuffer.length() > 0) {
                logBuffer.append("\n");
            }
            logBuffer.append(message);
            logTextView.setText(logBuffer.toString());
            if (logScrollView != null) {
                logScrollView.post(() -> logScrollView.fullScroll(View.FOCUS_DOWN));
            }
        });
    }

    private int parseIntSafe(EditTextBoldCursor edit, int fallback) {
        try {
            String s = edit.getText().toString().trim();
            if (s.isEmpty()) return fallback;
            return Math.max(0, Integer.parseInt(s));
        } catch (Exception e) {
            return fallback;
        }
    }

    private int parseFloodWaitSeconds(TLRPC.TL_error error) {
        if (error != null && error.text != null && error.text.startsWith("FLOOD_WAIT_")) {
            try {
                return Integer.parseInt(error.text.replace("FLOOD_WAIT_", ""));
            } catch (Exception ignore) {
            }
        }
        return -1;
    }

    private String formatError(TLRPC.TL_error error) {
        if (error == null || error.text == null) {
            return "Unknown error";
        }
        if (error.text.startsWith("FLOOD_WAIT_")) {
            return "FLOOD_WAIT (" + error.text.replace("FLOOD_WAIT_", "") + "s)";
        }
        if ("USER_ALREADY_PARTICIPANT".equals(error.text)) {
            return "USER_ALREADY_PARTICIPANT (sudah bergabung)";
        }
        return error.text;
    }

    // ==================== 1. MASS AUTO-JOIN ====================

    private void startMassJoin() {
        if (isRunning) {
            appendLog("[!] Proses lain sedang berjalan.");
            return;
        }
        String rawLink = joinLinkInput.getText().toString().trim();
        if (rawLink.isEmpty()) {
            appendLog("[!] Masukkan link grup terlebih dahulu.");
            return;
        }
        int minDelay = parseIntSafe(joinDelayMinInput, 3);
        int maxDelay = Math.max(minDelay, parseIntSafe(joinDelayMaxInput, 8));
        List<Integer> accounts = getActiveAccounts();
        if (accounts.isEmpty()) {
            appendLog("[!] Tidak ada akun aktif.");
            return;
        }

        isRunning = true;
        appendLog("=== Mulai Mass Auto-Join (" + accounts.size() + " akun) ===");
        runJoinNextAccount(accounts, 0, rawLink, minDelay, maxDelay);
    }

    private void runJoinNextAccount(List<Integer> accounts, int index, String rawLink, int minDelay, int maxDelay) {
        if (isDestroyed || index >= accounts.size()) {
            isRunning = false;
            appendLog("=== Mass Auto-Join selesai ===");
            return;
        }
        int account = accounts.get(index);
        String inviteHash = extractInviteHash(rawLink);
        if (inviteHash != null) {
            TLRPC.TL_messages_importChatInvite req = new TLRPC.TL_messages_importChatInvite();
            req.hash = inviteHash;
            ConnectionsManager.getInstance(account).sendRequest(req, (response, error) -> {
                if (error != null) {
                    appendLog("[Akun #" + account + "] Gagal/Info: " + formatError(error));
                } else {
                    appendLog("[Akun #" + account + "] Berhasil join (private invite).");
                }
                scheduleNextJoin(accounts, index + 1, rawLink, minDelay, maxDelay);
            });
        } else {
            String username = extractUsername(rawLink);
            if (username == null || username.isEmpty()) {
                appendLog("[!] Format link tidak valid: " + rawLink);
                isRunning = false;
                return;
            }
            TLRPC.TL_contacts_resolveUsername resolveReq = new TLRPC.TL_contacts_resolveUsername();
            resolveReq.username = username;
            ConnectionsManager.getInstance(account).sendRequest(resolveReq, (response, error) -> {
                if (error != null || !(response instanceof TLRPC.TL_contacts_resolvedPeer)) {
                    appendLog("[Akun #" + account + "] Resolve gagal: " + formatError(error));
                    scheduleNextJoin(accounts, index + 1, rawLink, minDelay, maxDelay);
                    return;
                }
                TLRPC.TL_contacts_resolvedPeer resolved = (TLRPC.TL_contacts_resolvedPeer) response;
                if (resolved.chats == null || resolved.chats.isEmpty()) {
                    appendLog("[Akun #" + account + "] Grup/channel tidak ditemukan.");
                    scheduleNextJoin(accounts, index + 1, rawLink, minDelay, maxDelay);
                    return;
                }
                TLRPC.Chat chat = resolved.chats.get(0);
                TLRPC.TL_channels_joinChannel joinReq = new TLRPC.TL_channels_joinChannel();
                TLRPC.TL_inputChannel inputChannel = new TLRPC.TL_inputChannel();
                inputChannel.channel_id = chat.id;
                inputChannel.access_hash = chat.access_hash;
                joinReq.channel = inputChannel;
                ConnectionsManager.getInstance(account).sendRequest(joinReq, (joinRes, joinErr) -> {
                    if (joinErr != null) {
                        appendLog("[Akun #" + account + "] Gagal/Info: " + formatError(joinErr));
                    } else {
                        appendLog("[Akun #" + account + "] Berhasil join @" + username);
                    }
                    scheduleNextJoin(accounts, index + 1, rawLink, minDelay, maxDelay);
                });
            });
        }
    }

    private void scheduleNextJoin(List<Integer> accounts, int nextIndex, String rawLink, int minDelay, int maxDelay) {
        if (isDestroyed || nextIndex >= accounts.size()) {
            isRunning = false;
            appendLog("=== Mass Auto-Join selesai ===");
            return;
        }
        int delaySec = minDelay + (maxDelay > minDelay ? random.nextInt(maxDelay - minDelay + 1) : 0);
        appendLog("... Menunggu " + delaySec + " detik sebelum akun berikutnya");
        AndroidUtilities.runOnUIThread(() -> runJoinNextAccount(accounts, nextIndex, rawLink, minDelay, maxDelay), delaySec * 1000L);
    }

    private String extractInviteHash(String link) {
        Matcher m1 = Pattern.compile("(?:t\\.me|telegram\\.me)/\\+([A-Za-z0-9_-]+)").matcher(link);
        if (m1.find()) return m1.group(1);
        Matcher m2 = Pattern.compile("(?:t\\.me|telegram\\.me)/joinchat/([A-Za-z0-9_-]+)").matcher(link);
        if (m2.find()) return m2.group(1);
        return null;
    }

    private String extractUsername(String link) {
        String s = link.trim();
        if (s.startsWith("@")) return s.substring(1);
        Matcher m = Pattern.compile("(?:t\\.me|telegram\\.me)/([A-Za-z0-9_]+)").matcher(s);
        if (m.find()) return m.group(1);
        return s.replaceAll("[^A-Za-z0-9_]", "");
    }

    // ==================== 2. IMPORT VCARD (.VCF) ====================

    private void pickVcfFile() {
        if (isRunning) {
            appendLog("[!] Proses lain sedang berjalan.");
            return;
        }
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("*/*");
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        try {
            startActivityForResult(Intent.createChooser(intent, "Pilih file .vcf"), REQUEST_CODE_PICK_VCF);
        } catch (Exception e) {
            appendLog("[!] Gagal membuka pemilih file: " + e.getMessage());
        }
    }

    @Override
    public void onActivityResultFragment(int requestCode, int resultCode, Intent data) {
        super.onActivityResultFragment(requestCode, resultCode, data);
        if (requestCode == REQUEST_CODE_PICK_VCF && resultCode == Activity.RESULT_OK && data != null && data.getData() != null) {
            Uri uri = data.getData();
            int delaySec = parseIntSafe(vcfDelayInput, 3);
            List<Integer> targetAccounts = getTargetAccountsFromSpinner(vcfAccountSpinner);
            if (targetAccounts.isEmpty()) {
                appendLog("[!] Tidak ada akun aktif.");
                return;
            }
            isRunning = true;
            Utilities.globalQueue.postRunnable(() -> {
                List<TLRPC.TL_inputPhoneContact> contacts = parseVcf(uri);
                if (contacts.isEmpty()) {
                    appendLog("[!] Tidak ada kontak valid di file .vcf.");
                    isRunning = false;
                    return;
                }
                appendLog("=== Import " + contacts.size() + " kontak ke " + targetAccounts.size() + " akun ===");
                Map<Integer, Integer> importedTotals = new HashMap<>();
                runVcfBatch(targetAccounts, 0, contacts, 0, delaySec, importedTotals);
            });
        }
    }

    private List<TLRPC.TL_inputPhoneContact> parseVcf(Uri uri) {
        List<TLRPC.TL_inputPhoneContact> list = new ArrayList<>();
        Activity act = getParentActivity();
        if (act == null) return list;
        try (InputStream is = act.getContentResolver().openInputStream(uri);
             BufferedReader reader = new BufferedReader(new InputStreamReader(is))) {
            String line;
            String currentName = "";
            String currentPhone = "";
            long clientId = 1;
            while ((line = reader.readLine()) != null) {
                String trimmed = line.trim();
                if (trimmed.equalsIgnoreCase("BEGIN:VCARD")) {
                    currentName = "";
                    currentPhone = "";
                } else if (trimmed.toUpperCase().startsWith("FN:") || trimmed.toUpperCase().startsWith("FN;")) {
                    int idx = trimmed.indexOf(':');
                    if (idx >= 0) currentName = trimmed.substring(idx + 1).trim();
                } else if (trimmed.toUpperCase().startsWith("TEL")) {
                    int idx = trimmed.indexOf(':');
                    if (idx >= 0 && currentPhone.isEmpty()) {
                        currentPhone = trimmed.substring(idx + 1).trim();
                    }
                } else if (trimmed.equalsIgnoreCase("END:VCARD")) {
                    if (!currentPhone.isEmpty()) {
                        TLRPC.TL_inputPhoneContact c = new TLRPC.TL_inputPhoneContact();
                        c.client_id = clientId++;
                        c.phone = currentPhone;
                        c.first_name = currentName.isEmpty() ? currentPhone : currentName;
                        c.last_name = "";
                        list.add(c);
                    }
                }
            }
        } catch (Exception e) {
            appendLog("[!] Error baca .vcf: " + e.getMessage());
        }
        return list;
    }

    private void runVcfBatch(List<Integer> accounts, int accIndex, List<TLRPC.TL_inputPhoneContact> contacts, int offset, int delaySec, Map<Integer, Integer> importedTotals) {
        if (isDestroyed || accIndex >= accounts.size()) {
            isRunning = false;
            appendLog("=== Ringkasan Import vCard ===");
            for (int acc : accounts) {
                int total = importedTotals.containsKey(acc) ? importedTotals.get(acc) : 0;
                appendLog("• Akun #" + acc + ": " + total + " kontak berhasil ditambahkan");
            }
            return;
        }
        if (offset >= contacts.size()) {
            runVcfBatch(accounts, accIndex + 1, contacts, 0, delaySec, importedTotals);
            return;
        }
        int account = accounts.get(accIndex);
        int end = Math.min(offset + 50, contacts.size());
        TLRPC.TL_contacts_importContacts req = new TLRPC.TL_contacts_importContacts();
        req.contacts.addAll(contacts.subList(offset, end));
        ConnectionsManager.getInstance(account).sendRequest(req, (response, error) -> {
            if (error != null) {
                appendLog("[Akun #" + account + "] Batch " + offset + "-" + end + " gagal: " + formatError(error));
            } else {
                int added = 0;
                if (response instanceof TLRPC.TL_contacts_importedContacts) {
                    added = ((TLRPC.TL_contacts_importedContacts) response).imported.size();
                }
                int prev = importedTotals.containsKey(account) ? importedTotals.get(account) : 0;
                importedTotals.put(account, prev + added);
                appendLog("[Akun #" + account + "] Batch " + offset + "-" + end + " sukses (" + added + " baru).");
            }
            AndroidUtilities.runOnUIThread(() -> runVcfBatch(accounts, accIndex, contacts, end, delaySec, importedTotals), delaySec * 1000L);
        });
    }

    // ==================== 3. AUTO CREATE GROUP ====================

    private void startAutoCreateGroups() {
        if (isRunning) {
            appendLog("[!] Proses lain sedang berjalan.");
            return;
        }
        String baseName = createBaseNameInput.getText().toString().trim();
        if (baseName.isEmpty()) {
            appendLog("[!] Masukkan nama dasar grup.");
            return;
        }
        int countPerAccount = Math.max(1, parseIntSafe(createCountInput, 1));
        int delaySec = parseIntSafe(createDelayInput, 5);
        List<Integer> accounts = getTargetAccountsFromSpinner(createAccountSpinner);
        if (accounts.isEmpty()) {
            appendLog("[!] Tidak ada akun aktif.");
            return;
        }

        isRunning = true;
        boolean hideHistory = createHistorySpinner != null && createHistorySpinner.getSelectedItemPosition() == 1;
        appendLog("=== Mulai Auto Create Supergroup (" + countPerAccount + "/akun, " + accounts.size() + " akun, " + (hideHistory ? "Tersembunyi" : "Terlihat") + ") ===");
        runCreateNextGroup(accounts, 0, 1, countPerAccount, baseName, delaySec, hideHistory);
    }

    private void runCreateNextGroup(List<Integer> accounts, int accIndex, int groupNum, int countPerAccount, String baseName, int delaySec, boolean hideHistory) {
        if (isDestroyed || accIndex >= accounts.size()) {
            isRunning = false;
            appendLog("=== Auto Create Group selesai ===");
            return;
        }
        if (groupNum > countPerAccount) {
            runCreateNextGroup(accounts, accIndex + 1, 1, countPerAccount, baseName, delaySec, hideHistory);
            return;
        }
        int account = accounts.get(accIndex);
        String groupTitle = baseName + " " + groupNum;
        TLRPC.TL_channels_createChannel req = new TLRPC.TL_channels_createChannel();
        req.title = groupTitle;
        req.about = "";
        req.megagroup = true;
        req.broadcast = false;
        ConnectionsManager.getInstance(account).sendRequest(req, (response, error) -> {
            if (error != null) {
                int floodWait = parseFloodWaitSeconds(error);
                if (floodWait > 0) {
                    appendLog("[Akun #" + account + "] " + formatError(error) + " - menunggu " + (floodWait + 1) + " detik...");
                    AndroidUtilities.runOnUIThread(() -> runCreateNextGroup(accounts, accIndex, groupNum, countPerAccount, baseName, delaySec, hideHistory), (floodWait + 1) * 1000L);
                    return;
                }
                appendLog("[Akun #" + account + "] Gagal buat '" + groupTitle + "': " + formatError(error));
            } else {
                appendLog("[Akun #" + account + "] Berhasil buat Supergroup '" + groupTitle + "'");
                if (response instanceof TLRPC.Updates) {
                    TLRPC.Updates updates = (TLRPC.Updates) response;
                    MessagesController.getInstance(account).processUpdates(updates, false);
                    if (updates.chats != null && !updates.chats.isEmpty()) {
                        TLRPC.Chat chat = updates.chats.get(0);
                        AndroidUtilities.runOnUIThread(() -> MessagesController.getInstance(account).putChats(updates.chats, false));

                        TLRPC.TL_messages_editChatDefaultBannedRights rightsReq = new TLRPC.TL_messages_editChatDefaultBannedRights();
                        TLRPC.TL_inputPeerChannel peer = new TLRPC.TL_inputPeerChannel();
                        peer.channel_id = chat.id;
                        peer.access_hash = chat.access_hash;
                        rightsReq.peer = peer;
                        TLRPC.TL_chatBannedRights rights = new TLRPC.TL_chatBannedRights();
                        rights.change_info = true;
                        rights.pin_messages = true;
                        rights.until_date = 0;
                        rightsReq.banned_rights = rights;
                        ConnectionsManager.getInstance(account).sendRequest(rightsReq, (r2, e2) -> {});

                        if (hideHistory) {
                            TLRPC.TL_channels_togglePreHistoryHidden histReq = new TLRPC.TL_channels_togglePreHistoryHidden();
                            TLRPC.TL_inputChannel inputChannel = new TLRPC.TL_inputChannel();
                            inputChannel.channel_id = chat.id;
                            inputChannel.access_hash = chat.access_hash;
                            histReq.channel = inputChannel;
                            histReq.enabled = true;
                            ConnectionsManager.getInstance(account).sendRequest(histReq, (r3, e3) -> {});
                        }
                    }
                }
            }
            int nextDelay = delaySec;
            if (groupNum % 5 == 0 && groupNum < countPerAccount) {
                nextDelay += 10;
                appendLog("[INFO] Tambahan delay 10 detik setelah 5 grup...");
            }
            AndroidUtilities.runOnUIThread(() -> runCreateNextGroup(accounts, accIndex, groupNum + 1, countPerAccount, baseName, delaySec, hideHistory), nextDelay * 1000L);
        });
    }
}
