package org.telegram.messenger;

import android.content.SharedPreferences;

public class WroxCommands {
    private static void toast(String s) {
        AndroidUtilities.runOnUIThread(() -> android.widget.Toast.makeText(
            ApplicationLoader.applicationContext, s,
            android.widget.Toast.LENGTH_LONG).show());
    }

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences("wrox", 0);
    }

    public static boolean premiumLocal() {
        return prefs().getBoolean("premium", false);
    }

    public static boolean ghostBlock(org.telegram.tgnet.TLObject o) {
        if (o == null) return false;
        if (!prefs().getBoolean("ghost", false)) return false;
        return o instanceof org.telegram.tgnet.TLRPC.TL_messages_readHistory
            || o instanceof org.telegram.tgnet.TLRPC.TL_channels_readHistory
            || o instanceof org.telegram.tgnet.TLRPC.TL_messages_setTyping
            || o instanceof org.telegram.tgnet.TLRPC.TL_messages_readMessageContents
            || o instanceof org.telegram.tgnet.TLRPC.TL_account_updateStatus;
    }

    private static void showMenu() {
        AndroidUtilities.runOnUIThread(() -> {
            org.telegram.ui.LaunchActivity a = org.telegram.ui.LaunchActivity.instance;
            if (a == null) return;
            final SharedPreferences sp = prefs();
            final String[] names = {"Ghost mod", "Premium görünümü (sadece bu telefon)"};
            final boolean[] vals = {sp.getBoolean("ghost", false), sp.getBoolean("premium", false)};
            new android.app.AlertDialog.Builder(a)
                .setTitle("Wrox Gram")
                .setMultiChoiceItems(names, vals, (d, which, checked) ->
                    sp.edit().putBoolean(which == 0 ? "ghost" : "premium", checked).apply())
                .setPositiveButton("Tamam", null)
                .show();
        });
    }

    public static boolean handle(int account, SendMessagesHelper.SendMessageParams p) {
        if (p == null || p.message == null) return false;
        String text = p.message.trim();
        if (!text.startsWith(".")) return false;
        final long dialogId = p.peer;

        if (text.equals(".menu")) {
            showMenu();
            return true;
        }

        if (text.equals(".mute") || text.equals(".unmute")) {
            SharedPreferences.Editor e = MessagesController.getNotificationsSettings(account).edit();
            if (text.equals(".mute")) {
                e.putInt("notify2_" + dialogId, 2);
            } else {
                e.remove("notify2_" + dialogId);
            }
            e.apply();
            NotificationCenter.getInstance(account).postNotificationName(NotificationCenter.notificationsSettingsUpdated);
            return true;
        }

        if (text.equals(".id")) {
            toast("ID: " + dialogId);
            return true;
        }

        if (text.equals(".ghost") || text.equals(".ghostoff")) {
            boolean on = text.equals(".ghost");
            prefs().edit().putBoolean("ghost", on).apply();
            toast(on ? "Ghost mod açık" : "Ghost mod kapalı");
            return true;
        }

        if (text.equals(".ban") || text.equals(".unban")
                || text.startsWith(".ban ") || text.startsWith(".unban ")) {
            final boolean ban = text.startsWith(".ban");
            long userId = 0;
            String[] parts = text.split(" ");
            if (parts.length > 1) {
                try {
                    userId = Long.parseLong(parts[1]);
                } catch (Exception ex) {
                    return true;
                }
            } else if (p.replyToMsg != null) {
                userId = p.replyToMsg.getFromChatId();
            }
            if (userId <= 0 || dialogId >= 0) {
                toast("Grupta, bir mesaja yanıt vererek kullanın");
                return true;
            }
            long chatId = -dialogId;
            org.telegram.tgnet.TLRPC.TL_channels_editBanned req = new org.telegram.tgnet.TLRPC.TL_channels_editBanned();
            req.channel = MessagesController.getInstance(account).getInputChannel(chatId);
            req.participant = MessagesController.getInstance(account).getInputPeer(userId);
            req.banned_rights = new org.telegram.tgnet.TLRPC.TL_chatBannedRights();
            req.banned_rights.view_messages = ban;
            req.banned_rights.until_date = 0;
            org.telegram.tgnet.ConnectionsManager.getInstance(account).sendRequest(req, (response, error) -> {
                toast(error == null ? "Tamam" : "Hata: " + error.text);
            });
            return true;
        }

        if (text.startsWith(".spam ")) {
            String[] parts = text.split(" ", 3);
            if (parts.length < 3) return true;
            int count;
            try {
                count = Integer.parseInt(parts[1]);
            } catch (Exception ex) {
                return true;
            }
            if (count < 1) return true;
            if (count > 10) count = 10;
            final String msg = parts[2];
            if (msg.startsWith(".")) return true;
            for (int i = 0; i < count; i++) {
                AndroidUtilities.runOnUIThread(() -> {
                    SendMessagesHelper.getInstance(account).sendMessage(
                        SendMessagesHelper.SendMessageParams.of(msg, dialogId));
                }, i * 2000L);
            }
            return true;
        }
        return false;
    }
}
