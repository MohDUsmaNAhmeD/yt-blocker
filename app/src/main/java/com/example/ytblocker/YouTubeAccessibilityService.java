package com.example.ytblocker;

import android.accessibilityservice.AccessibilityService;
import android.util.Log;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

import java.util.List;
import java.util.regex.Pattern;

public class YouTubeAccessibilityService extends AccessibilityService {

    private static final String TAG = "YTBlocker";
    // Regex for Devanagari script (Hindi, Marathi, etc.)
    private static final Pattern HINDI_PATTERN = Pattern.compile("[\\u0900-\\u097F]+");
    
    // List of keywords to block (Indian channels/content)
    private static final String[] BLOCKED_KEYWORDS = {
            "t-series", "set india", "zee tv", "sony sab", "colors tv", "chuchu tv",
            "aaj tak", "india tv", "abp news", "republic bharat"
    };

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event.getPackageName() == null || !event.getPackageName().toString().equals("com.google.android.youtube")) {
            return;
        }

        AccessibilityNodeInfo rootNode = getRootInActiveWindow();
        if (rootNode == null) return;

        // 1. Check for Shorts and Block
        if (isShortsVisible(rootNode)) {
            Log.d(TAG, "Shorts detected! Performing BACK action.");
            performGlobalAction(GLOBAL_ACTION_BACK);
            return; // Don't check for content if we are already backing out
        }

        // 2. Check for Restricted Content (Indian/Hindi)
        // We only want to block if we are in a "Watch" state to avoid breaking the feed scrolling too much,
        // but the user asked to "block all ways", so let's be aggressive.
        if (containsRestrictedContent(rootNode)) {
            Log.d(TAG, "Restricted content detected! Performing BACK action.");
            performGlobalAction(GLOBAL_ACTION_BACK);
        }
    }

    private boolean isShortsVisible(AccessibilityNodeInfo root) {
        // Strategy 1: Look for the specific "reel" container ID used by YouTube Shorts
        List<AccessibilityNodeInfo> reels = root.findAccessibilityNodeInfosByViewId("com.google.android.youtube:id/reel_recycler");
        if (reels != null && !reels.isEmpty()) {
            return true;
        }
        
        // Strategy 2: Look for "Shorts" text in a specific header location? 
        // This is riskier as it might match the "Shorts" tab button in the bottom bar.
        // We want to block the *player*, not the button (unless we want to prevent clicking it).
        // If the user is IN the shorts player, the reel_recycler is usually present.
        
        return false;
    }

    private boolean containsRestrictedContent(AccessibilityNodeInfo node) {
        if (node == null) return false;

        CharSequence text = node.getText();
        CharSequence desc = node.getContentDescription();

        if (isRestricted(text) || isRestricted(desc)) {
            // We found restricted content.
            // To be safe, we should check if this content is actually being *displayed* as the main video.
            // But for now, if it's on screen, we flag it.
            // NOTE: This might cause issues if a restricted video is just visible in the "Up Next" list.
            // A more advanced version would check if the node is inside the "player_view".
            return true;
        }

        // Recursive check for children
        for (int i = 0; i < node.getChildCount(); i++) {
            if (containsRestrictedContent(node.getChild(i))) {
                return true;
            }
        }
        return false;
    }

    private boolean isRestricted(CharSequence text) {
        if (text == null) return false;
        String s = text.toString().toLowerCase();

        // Check for Hindi characters
        if (HINDI_PATTERN.matcher(text).find()) {
            Log.d(TAG, "Blocked due to Hindi script: " + s);
            return true;
        }

        // Check for Keywords
        for (String keyword : BLOCKED_KEYWORDS) {
            if (s.contains(keyword)) {
                Log.d(TAG, "Blocked due to keyword: " + keyword);
                return true;
            }
        }

        return false;
    }

    @Override
    public void onInterrupt() {
        Log.d(TAG, "Service Interrupted");
    }
}
