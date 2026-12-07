package app.bayt;

import android.accessibilityservice.AccessibilityService;
import android.app.ActivityOptions;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.View;
import android.view.ViewTreeObserver;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;

/**
 * Takes the Home button for Bayt. Approach from dumbtv home's Guard (MIT, github.com/humblemuzzu/dumbtv)
 * and FireFrame's HOME_PRESSED listener (MIT, github.com/dyascj/FireFrame):
 *
 * Fire OS always sends Home to Amazon's protected launcher. When Amazon's home window appears (or,
 * about half a second earlier, when Amazon's launcher broadcasts HOME_PRESSED), a plain overlay covers
 * the screen so Amazon's layout never paints, and Bayt is started through an alarm PendingIntent:
 * system_server sends it, so Android's 5-second app-switch delay after Home does not apply
 * (install.sh sets alarm min_futurity=0 so it fires at once). Android 11 only allows the start while
 * this app has a visible window, so the alarm is set once the cover has drawn.
 *
 * When the screen turns off, the Janitor is scheduled to close apps left open in the background. The same
 * service shows the adhan banner (an accessibility overlay is the only window Fire OS lets an app draw
 * over others without a settings screen it hides). Each behaviour has a switch in Bayt's Settings.
 */
public final class Guard extends AccessibilityService {
    static final String AMAZON = "com.amazon.tv.launcher";
    private static final String AMAZON_HOME = "com.amazon.tv.launcher.ui.HomeActivity_vNext";
    private static final long COVER_MAX_MS = 1500, LAUNCH_FALLBACK_MS = 150;

    static Guard running;
    static volatile boolean paused;
    /** Until then, Amazon's "home pressed" and home window come from Bayt opening Amazon's screens, not the remote. */
    static volatile long graceUntil;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable uncover = this::uncover;
    private final Runnable launch = () -> home(this);
    private final Runnable wake = () -> { log("wake: pressing Home so the TV switches to the stick"); performGlobalAction(GLOBAL_ACTION_HOME); };
    private static final long WAKE_HOME_MS = 600;
    private View cover;
    private boolean onAmazonHome;

    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            String a = i.getAction();
            if (Intent.ACTION_SCREEN_OFF.equals(a)) {
                handler.removeCallbacks(wake);
                log("screen off (onAmazonHome=" + onAmazonHome + ")");
                if (Prefs.on(Prefs.JANITOR)) Janitor.schedule(c);
            } else if (Intent.ACTION_SCREEN_ON.equals(a)) {
                log("screen on (onAmazonHome=" + onAmazonHome + ")");
                Janitor.cancel(c);
                // Waking the stick (Fire TV remote's power button, or the TV switching to it) should land
                // on Bayt with the TV showing it. Fire OS only asks the TV to switch to the stick (HDMI-CEC
                // One Touch Play) when Home is pressed, so press Home: that also brings Bayt to the front.
                if (Prefs.on(Prefs.WAKE_HOME) && Prefs.on(Prefs.HOME_BUTTON)) handler.postDelayed(wake, WAKE_HOME_MS);
            } else { // the Home button itself always brings Bayt back, also from Settings or Amazon's screen
                if (!Prefs.on(Prefs.HOME_BUTTON)) return;
                if (SystemClock.elapsedRealtime() < graceUntil) { log("home broadcast ignored (Bayt opened Amazon)"); return; }
                paused = false;
                log("home pressed broadcast");
                launchWhenCovered();
            }
        }
    };

    static void home(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        am.setExact(AlarmManager.ELAPSED_REALTIME_WAKEUP, SystemClock.elapsedRealtime(), launchIntent(c));
    }

    private static PendingIntent launchIntent(Context c) {
        Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setClass(c, Home.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        return PendingIntent.getActivity(c, 0, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE,
                ActivityOptions.makeCustomAnimation(c, 0, 0).toBundle());
    }

    /** Another app came to the front: drop a queued launch so it cannot pull the user back. */
    private static void arrived(Context c) {
        ((AlarmManager) c.getSystemService(Context.ALARM_SERVICE)).cancel(launchIntent(c));
    }

    /** Opens Amazon's own home screen on purpose (its profiles and menus), until another app opens. */
    static void amazon(Context c) {
        paused = true;
        graceUntil = SystemClock.elapsedRealtime() + 3000;
        c.startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setPackage(AMAZON)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }

    /** Fire TV settings: on Fire OS 8 its main grid lives in Amazon's launcher, so leave it uncovered. */
    static void settings(Context c) {
        paused = true;
        graceUntil = SystemClock.elapsedRealtime() + 3000;
        try { // Amazon's settings grid directly, without the bounce through its home screen
            c.startActivity(new Intent("amazon.intent.action.MAINSETTINGS").addCategory("android.intent.category.MAINSETTINGS")
                    .setClassName(AMAZON, AMAZON + ".ui.MainSettingsActivity").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (RuntimeException e) {
            c.startActivity(new Intent(android.provider.Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        }
    }

    /** Bayt is on screen: lift the cover. */
    static void shown() {
        if (running != null) running.uncover();
    }

    @Override protected void onServiceConnected() {
        running = this;
        cover = new View(this);
        cover.setBackgroundColor(Ui.BG);
        cover.setVisibility(View.GONE);
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(-1, -1,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.OPAQUE);
        lp.windowAnimations = 0;
        ((WindowManager) getSystemService(WINDOW_SERVICE)).addView(cover, lp);
        IntentFilter f = new IntentFilter(Intent.ACTION_SCREEN_OFF);
        f.addAction(Intent.ACTION_SCREEN_ON);
        f.addAction("com.amazon.tv.launcher.HOME_PRESSED");
        f.addAction("amazon.intent.action.HOME_PRESSED");
        registerReceiver(receiver, f);
        Adhan.schedule(this);
        log("connected");
    }

    @Override public void onDestroy() {
        endAdhan();
        handler.removeCallbacksAndMessages(null);
        try { unregisterReceiver(receiver); } catch (IllegalArgumentException ignored) {}
        if (cover != null) ((WindowManager) getSystemService(WINDOW_SERVICE)).removeView(cover);
        if (running == this) running = null;
        super.onDestroy();
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        if (e.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return;
        CharSequence pkg = e.getPackageName(), cls = e.getClassName();
        if (pkg == null) return;
        if (!AMAZON.contentEquals(pkg)) {
            if ("com.android.systemui".contentEquals(pkg) || "android".contentEquals(pkg)) return;
            boolean own = getPackageName().contentEquals(pkg);
            // A non-activity window of our own (the cover itself) says nothing about what is in front.
            if (own && (cls == null || !cls.toString().startsWith("app.bayt."))) return;
            onAmazonHome = false;
            log("window " + pkg + "/" + cls);
            // The remote's Apps button opens Amazon's app list through an Appstore link, drawn on Amazon's
            // home screen: leave it open (like the Settings tile) until Home is pressed.
            if ("com.amazon.venezia".contentEquals(pkg)) { // Appstore: its link screen has no activity class name
                paused = true;
                graceUntil = SystemClock.elapsedRealtime() + 3000;
                log("apps button: Amazon's app list stays open");
                return;
            }
            // Amazon's own screens (Settings pages and the like) keep Bayt out of the way; Bayt itself or
            // any real app (Downloader, Netflix...) ends the pause.
            if (!own && pkg.toString().startsWith("com.amazon.")) return;
            paused = false;
            if (!own) arrived(this);
            return;
        }
        onAmazonHome = cls != null && AMAZON_HOME.contentEquals(cls);
        log("amazon window " + cls);
        if (onAmazonHome && !paused && !Home.inFront && Prefs.on(Prefs.HOME_BUTTON)) launchWhenCovered();
    }

    private void launchWhenCovered() {
        handler.removeCallbacks(launch);
        if (cover == null) { home(this); return; }
        boolean already = cover.getVisibility() == View.VISIBLE;
        cover.setVisibility(View.VISIBLE);
        handler.removeCallbacks(uncover);
        handler.postDelayed(uncover, COVER_MAX_MS);
        if (already) { home(this); return; }
        cover.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
            @Override public boolean onPreDraw() {
                cover.getViewTreeObserver().removeOnPreDrawListener(this);
                handler.removeCallbacks(launch);
                home(Guard.this);
                return true;
            }
        });
        handler.postDelayed(launch, LAUNCH_FALLBACK_MS);
    }

    private void uncover() {
        handler.removeCallbacks(uncover);
        if (cover != null) cover.setVisibility(View.GONE);
    }

    // ---- adhan ---------------------------------------------------------------------------------------

    private View banner;
    private MediaPlayer adhan;
    private AudioFocusRequest focus;
    private final Runnable end = this::endAdhan;

    /** A banner over whatever is on screen and the short adhan; other apps pause for it (audio focus). */
    void adhan(int prayer, String name, String arabic, String time, boolean silent) {
        endAdhan();
        log("adhan: " + name + (silent ? " (silent preview)" : ""));
        if (silent) { showBanner(prayer, name, arabic, time, 7500); handler.postDelayed(end, 8000); return; }
        AudioManager am = (AudioManager) getSystemService(AUDIO_SERVICE);
        AudioAttributes aa = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build();
        focus = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT).setAudioAttributes(aa)
                .setOnAudioFocusChangeListener(f -> {}).build();
        am.requestAudioFocus(focus);
        Player.hold(true); // Bayt's own players don't follow audio focus
        Live.hold(true);
        adhan = MediaPlayer.create(this, R.raw.adhan, aa, am.generateAudioSessionId());
        showBanner(prayer, name, arabic, time, adhan != null ? adhan.getDuration() : 0);
        if (adhan == null) { handler.postDelayed(end, 8000); return; }
        adhan.setOnCompletionListener(mp -> handler.post(end));
        adhan.start();
        handler.postDelayed(end, 60_000); // safety net
    }

    private void endAdhan() {
        handler.removeCallbacks(end);
        if (adhan != null) { adhan.release(); adhan = null; }
        if (focus != null) {
            ((AudioManager) getSystemService(AUDIO_SERVICE)).abandonAudioFocusRequest(focus);
            focus = null;
            Player.hold(false);
            Live.hold(false);
        }
        if (banner != null) {
            final View b = banner;
            banner = null;
            b.animate().alpha(0f).setDuration(200)
                    .withEndAction(() -> { try { ((WindowManager) getSystemService(WINDOW_SERVICE)).removeView(b); } catch (RuntimeException ignored) {} })
                    .start();
        }
    }

    /**
     * No box: a soft dark fade across the top of the screen with the prayer's sky icon, its Arabic name large,
     * the English name and time beneath, and a thin gold line that runs down while the adhan plays.
     */
    private void showBanner(int prayer, String name, String arabic, String time, long ms) {
        Context c = this;
        FrameLayout shade = new FrameLayout(c);
        shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[] {0xF7060A12, 0xF0060A12, 0xB3060A12, 0x00060A12}));
        LinearLayout row = new LinearLayout(c);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(new PrayerIcon(c, prayer), new LinearLayout.LayoutParams(Ui.dp(c, 54), Ui.dp(c, 54)));
        LinearLayout words = new LinearLayout(c);
        words.setOrientation(LinearLayout.VERTICAL);
        words.setPadding(Ui.dp(c, 18), 0, 0, 0);
        TextView ar = Ui.text(c, 34, Ui.TEXT, Ui.BOLD);
        ar.setText(arabic);
        ar.setGravity(Gravity.LEFT);
        ar.setTextAlignment(View.TEXT_ALIGNMENT_GRAVITY);
        words.addView(ar);
        TextView en = Ui.text(c, 16, Ui.DIM, Ui.MEDIUM);
        en.setText(name + "   " + time);
        en.setLetterSpacing(0.04f);
        words.addView(en);
        View line = new View(c); // runs down with the adhan
        line.setBackground(Ui.round(Ui.GOLD, Ui.dp(c, 1)));
        line.setPivotX(0);
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(Ui.dp(c, 150), Ui.dp(c, 2));
        lp2.topMargin = Ui.dp(c, 10);
        words.addView(line, lp2);
        row.addView(words);
        FrameLayout.LayoutParams rp = Ui.flp(-2, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        rp.topMargin = Ui.dp(c, 34);
        rp.bottomMargin = Ui.dp(c, 80);
        shade.addView(row, rp);

        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(-1, -2,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP;
        lp.windowAnimations = 0;
        shade.setAlpha(0f);
        row.setTranslationY(-Ui.dp(c, 16));
        ((WindowManager) getSystemService(WINDOW_SERVICE)).addView(shade, lp);
        shade.animate().alpha(1f).setDuration(500).start();
        row.animate().translationY(0).setDuration(500).start();
        if (ms > 0) line.animate().scaleX(0f).setStartDelay(500).setDuration(ms).setInterpolator(null).start();
        banner = shade;
    }

    static void log(String s) {
        Log.i("Bayt", "guard: " + s + " (homeInFront=" + Home.inFront + " paused=" + paused + ")");
    }

    /**
     * Keys pass straight through, except while the adhan banner is up: then Back, OK and Play/Pause dismiss
     * it (and stop the adhan) instead of reaching the app underneath, which resumes by itself.
     */
    @Override protected boolean onKeyEvent(android.view.KeyEvent e) {
        if (banner == null) return false;
        switch (e.getKeyCode()) {
            case android.view.KeyEvent.KEYCODE_BACK: case android.view.KeyEvent.KEYCODE_DPAD_CENTER:
            case android.view.KeyEvent.KEYCODE_ENTER: case android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
            case android.view.KeyEvent.KEYCODE_MEDIA_PAUSE: case android.view.KeyEvent.KEYCODE_MEDIA_PLAY:
                if (e.getAction() == android.view.KeyEvent.ACTION_UP) { log("adhan: dismissed"); handler.post(end); }
                return true;
        }
        return false;
    }

    @Override public void onInterrupt() {}
}
