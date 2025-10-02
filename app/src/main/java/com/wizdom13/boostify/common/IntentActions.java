package com.wizdom13.boostify.common;

import com.wizdom13.boostify.BuildConfig;

public final class IntentActions {
    private IntentActions() {}

    // Actions
    public static final String ACTION_MESSAGE_SENT       = BuildConfig.APPLICATION_ID + ".MESSAGE_SENT";
    public static final String ACTION_MESSAGE_RECEIVED   = BuildConfig.APPLICATION_ID + ".MESSAGE_RECEIVED";
    public static final String ACTION_ADD_TRUSTED_DOMAIN = BuildConfig.APPLICATION_ID + ".action.ADD_TRUSTED_DOMAIN";
    public static final String ACTION_ADD_BLOCKED_DOMAIN = BuildConfig.APPLICATION_ID + ".action.ADD_BLOCKED_DOMAIN";
    public static final String ACTION_SENDLATER_REGISTER = BuildConfig.APPLICATION_ID + ".SENDLATER_REGISTER";
    public static final String ACTION_LINK_PROMPT        = BuildConfig.APPLICATION_ID + ".LINK_PROMPT";
    public static final String ACTION_SENDLATER_CHANGED  = BuildConfig.APPLICATION_ID + ".SENDLATER_CHANGED";

    // Extras (target)
    public static final String EXTRA_NUMBER = "number";    // e.g., +13138800880
    public static final String EXTRA_JID = "jid";          // full jid, e.g., 12345@s.whatsapp.net or ...@g.us

    // Extras (payload)
    public static final String EXTRA_MESSAGE = "message";   // text message
    public static final String EXTRA_URI = "uri";           // file:// or content://
    public static final String EXTRA_MIME = "mime";         // image/jpeg, application/pdf, image/webp (sticker), etc.
    public static final String EXTRA_CAPTION = "caption";   // optional caption for media
}
