package org.telegram.messenger;

import android.content.SharedPreferences;

public class WroxCommands {
    private static void toast(final String s) {
        AndroidUtilities.runOnUIThread(() -> {
            android.widget.Toast.makeText(ApplicationLoader.applicationContext, s,
                android.widget.Toast.LENGTH_LONG).show();
        });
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
        String n = o.getClass().getName();
        return n.contains("readHistory")
            || n.contains("setTyping")
            || n.contains("readMessageContents")
            || n.contains("updateStatus");
    }

    private static void send(final int account, final long dialogId, final String msg) {
        if (msg == null || msg.length() == 0 || msg.startsWith(".")) return;
        AndroidUtilities.runOnUIThread(() -> {
            SendMessagesHelper.getInstance(account).sendMessage(
                SendMessagesHelper.SendMessageParams.of(msg, dialogId));
        });
    }

    private static String arg(String text, SendMessagesHelper.SendMessageParams p) {
        int i = text.indexOf(' ');
        if (i >= 0 && i + 1 < text.length()) return text.substring(i + 1);
        if (p.replyToMsg != null && p.replyToMsg.messageOwner != null
                && p.replyToMsg.messageOwner.message != null) {
            return p.replyToMsg.messageOwner.message;
        }
        return "";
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

    private static void showHelp() {
        AndroidUtilities.runOnUIThread(() -> {
            org.telegram.ui.LaunchActivity a = org.telegram.ui.LaunchActivity.instance;
            if (a == null) return;
            new android.app.AlertDialog.Builder(a)
                .setTitle("Wrox Gram komutlar")
                .setMessage(".menu  .help  .ping  .id\n"
                    + ".ghost  .ghostoff  .ghostdurum\n"
                    + ".mute [dakika]  .unmute\n"
                    + ".ban  .unban (yanıtla ya da ID)\n"
                    + ".spam 5 metin (en fazla 10)\n"
                    + ".echo metin\n"
                    + ".upper  .lower  .rev  .mock  .space  .clap\n"
                    + ".dice  .dart  .slot  .basket  .foot  .bowl\n"
                    + ".rand 1 100")
                .setPositiveButton("Tamam", null)
                .show();
        });
    }

    public static boolean handle(final int account, SendMessagesHelper.SendMessageParams p) {
        if (p == null || p.message == null) return false;
        String text = p.message.trim();
        if (!text.startsWith(".")) return false;
        final long dialogId = p.peer;
        String cmd = text.split(" ")[0].toLowerCase();

        switch (cmd) {
            case ".menu":
                showMenu();
                return true;
            case ".help":
                showHelp();
                return true;
            case ".ping":
                toast("pong");
                return true;
            case ".id":
                toast("ID: " + dialogId);
                return true;
            case ".ghost":
                prefs().edit().putBoolean("ghost", true).apply();
                toast("Ghost mod açık");
                return true;
            case ".ghostoff":
                prefs().edit().putBoolean("ghost", false).apply();
                toast("Ghost mod kapalı");
                return true;
            case ".ghostdurum":
                toast(prefs().getBoolean("ghost", false) ? "Ghost mod açık" : "Ghost mod kapalı");
                return true;
            case ".mute": {
                SharedPreferences.Editor ed = MessagesController.getNotificationsSettings(account).edit();
                String[] parts = text.split(" ");
                int minutes = 0;
                if (parts.length > 1) {
                    try {
                        minutes = Integer.parseInt(parts[1]);
                    } catch (Exception ex) {
                        minutes = 0;
                    }
                }
                if (minutes > 0) {
                    ed.putInt("notify2_" + dialogId, 3);
                    ed.putInt("notifyuntil_" + dialogId, (int) (System.currentTimeMillis() / 1000L) + minutes * 60);
                } else {
                    ed.putInt("notify2_" + dialogId, 2);
                }
                ed.apply();
                NotificationCenter.getInstance(account).postNotificationName(NotificationCenter.notificationsSettingsUpdated);
                toast("Sessize alındı");
                return true;
            }
            case ".unmute": {
                SharedPreferences.Editor ed = MessagesController.getNotificationsSettings(account).edit();
                ed.remove("notify2_" + dialogId);
                ed.remove("notifyuntil_" + dialogId);
                ed.apply();
                NotificationCenter.getInstance(account).postNotificationName(NotificationCenter.notificationsSettingsUpdated);
                toast("Sessiz kaldırıldı");
                return true;
            }
            case ".ban":
            case ".unban": {
                final boolean ban = cmd.equals(".ban");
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
            case ".spam": {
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
            case ".echo":
                send(account, dialogId, arg(text, p));
                return true;
            case ".upper":
                send(account, dialogId, arg(text, p).toUpperCase());
                return true;
            case ".lower":
                send(account, dialogId, arg(text, p).toLowerCase());
                return true;
            case ".rev":
                send(account, dialogId, new StringBuilder(arg(text, p)).reverse().toString());
                return true;
            case ".mock": {
                String s = arg(text, p);
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < s.length(); i++) {
                    char c = s.charAt(i);
                    sb.append(i % 2 == 0 ? Character.toLowerCase(c) : Character.toUpperCase(c));
                }
                send(account, dialogId, sb.toString());
                return true;
            }
            case ".space": {
                String s = arg(text, p);
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < s.length(); i++) {
                    sb.append(s.charAt(i));
                    if (i < s.length() - 1) sb.append(' ');
                }
                send(account, dialogId, sb.toString());
                return true;
            }
            case ".clap": {
                String[] w = arg(text, p).split(" ");
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < w.length; i++) {
                    sb.append(w[i]);
                    if (i < w.length - 1) sb.append(" \uD83D\uDC4F ");
                }
                send(account, dialogId, sb.toString());
                return true;
            }
            case ".dice":
                send(account, dialogId, "\uD83C\uDFB2");
                return true;
            case ".dart":
                send(account, dialogId, "\uD83C\uDFAF");
                return true;
            case ".slot":
                send(account, dialogId, "\uD83C\uDFB0");
                return true;
            case ".basket":
                send(account, dialogId, "\uD83C\uDFC0");
                return true;
            case ".foot":
                send(account, dialogId, "\u26BD");
                return true;
            case ".bowl":
                send(account, dialogId, "\uD83C\uDFB3");
                return true;
            case ".rand": {
                String[] parts = text.split(" ");
                int lo = 1;
                int hi = 100;
                try {
                    if (parts.length > 2) {
                        lo = Integer.parseInt(parts[1]);
                        hi = Integer.parseInt(parts[2]);
                    }
                } catch (Exception ex) {
                    lo = 1;
                    hi = 100;
                }
                if (hi < lo) {
                    int t = lo;
                    lo = hi;
                    hi = t;
                }
                int r = lo + new java.util.Random().nextInt(hi - lo + 1);
                toast("Sayı: " + r);
                return true;
            }
            default:
                return false;
        }
    }
}
