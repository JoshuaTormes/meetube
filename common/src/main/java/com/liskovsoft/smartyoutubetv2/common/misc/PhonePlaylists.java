package com.liskovsoft.smartyoutubetv2.common.misc;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.Nullable;
import android.util.Pair;

import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Video playlists kept on the phone, no account needed. Each one is pinned to the You page like a
 * saved playlist (a pinned {@link Video} whose playlistId starts with {@link #PREFIX}) and its grid
 * is a local one, read from here.
 *
 * <p>Stored as one JSON array in its own prefs: {@code [{id, name, videos: [{v, t, a, s, ch, img}]}]}.
 * Rewritten on every change; fine to a few thousand videos.
 */
public final class PhonePlaylists {
    /** The playlistId of a phone playlist's pinned card. Never sent to YouTube. */
    public static final String PREFIX = "phone:";
    private static final String PREFS = "phone_playlists";
    private static final String KEY = "playlists";

    private PhonePlaylists() {
    }

    public static boolean isPhone(@Nullable String playlistId) {
        return playlistId != null && playlistId.startsWith(PREFIX);
    }

    public static boolean isPhone(@Nullable Video video) {
        return video != null && isPhone(video.playlistId);
    }

    // ------------------------------------------------------------------------------ store

    private static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static synchronized JSONArray load(Context c) {
        try {
            return new JSONArray(prefs(c).getString(KEY, "[]"));
        } catch (JSONException e) {
            return new JSONArray();
        }
    }

    private static synchronized void store(Context c, JSONArray all) {
        prefs(c).edit().putString(KEY, all.toString()).apply();
    }

    @Nullable
    private static JSONObject find(JSONArray all, String playlistId) {
        for (int i = 0; i < all.length(); i++) {
            JSONObject p = all.optJSONObject(i);
            if (p != null && playlistId.equals(PREFIX + p.optString("id"))) {
                return p;
            }
        }
        return null;
    }

    private static JSONArray videosOf(JSONObject playlist) {
        JSONArray videos = playlist.optJSONArray("videos");
        if (videos == null) {
            videos = new JSONArray();
            try {
                playlist.put("videos", videos);
            } catch (JSONException ignored) {
            }
        }
        return videos;
    }

    // ------------------------------------------------------------------------------ edits

    /** A new, empty playlist; its playlistId. */
    public static synchronized String create(Context c, String name) {
        JSONArray all = load(c);
        String id = Long.toString(System.currentTimeMillis(), 36);
        try {
            all.put(new JSONObject().put("id", id).put("name", name).put("videos", new JSONArray()));
        } catch (JSONException ignored) {
        }
        store(c, all);
        return PREFIX + id;
    }

    /** Adds the video at the end unless it is there already; whether it was added. */
    public static synchronized boolean add(Context c, String playlistId, Video video) {
        if (video == null || video.videoId == null) {
            return false;
        }
        JSONArray all = load(c);
        JSONObject p = find(all, playlistId);
        if (p == null || indexOf(videosOf(p), video.videoId) != -1) {
            return false;
        }
        try {
            JSONObject v = new JSONObject().put("v", video.videoId);
            if (video.title != null) v.put("t", video.title);
            if (video.author != null) v.put("a", video.author);
            if (video.secondTitle != null) v.put("s", video.secondTitle.toString());
            if (video.channelId != null) v.put("ch", video.channelId);
            if (video.cardImageUrl != null) v.put("img", video.cardImageUrl);
            videosOf(p).put(v);
        } catch (JSONException ignored) {
            return false;
        }
        store(c, all);
        return true;
    }

    public static synchronized void remove(Context c, String playlistId, String videoId) {
        JSONArray all = load(c);
        JSONObject p = find(all, playlistId);
        if (p == null) {
            return;
        }
        JSONArray videos = videosOf(p);
        int i = indexOf(videos, videoId);
        if (i != -1) {
            videos.remove(i);
            store(c, all);
        }
    }

    /**
     * Puts the listed videos in that order, in the places they hold among the rest: a video the
     * list leaves out (one the grid hid) keeps its place. Whether the playlist changed.
     */
    public static synchronized boolean reorder(Context c, String playlistId, List<String> videoIds) {
        JSONArray all = load(c);
        JSONObject p = find(all, playlistId);
        if (p == null) {
            return false;
        }
        JSONArray videos = videosOf(p);
        Set<String> wanted = new HashSet<>(videoIds);
        Map<String, JSONObject> byId = new HashMap<>();
        List<Integer> slots = new ArrayList<>();
        for (int i = 0; i < videos.length(); i++) {
            JSONObject v = videos.optJSONObject(i);
            String id = v != null ? v.optString("v") : null;
            if (id != null && wanted.contains(id) && !byId.containsKey(id)) {
                byId.put(id, v);
                slots.add(i);
            }
        }
        List<JSONObject> ordered = new ArrayList<>(); // as many as slots: each one is taken once
        for (String id : videoIds) {
            JSONObject v = byId.remove(id);
            if (v != null) {
                ordered.add(v);
            }
        }
        boolean changed = false;
        try {
            for (int k = 0; k < slots.size(); k++) {
                changed |= videos.opt(slots.get(k)) != ordered.get(k);
                videos.put(slots.get(k), ordered.get(k));
            }
        } catch (JSONException e) {
            return false;
        }
        if (changed) {
            store(c, all);
        }
        return changed;
    }

    public static synchronized boolean contains(Context c, String playlistId, String videoId) {
        JSONObject p = find(load(c), playlistId);
        return p != null && indexOf(videosOf(p), videoId) != -1;
    }

    public static synchronized void delete(Context c, String playlistId) {
        JSONArray all = load(c);
        for (int i = 0; i < all.length(); i++) {
            JSONObject p = all.optJSONObject(i);
            if (p != null && playlistId.equals(PREFIX + p.optString("id"))) {
                all.remove(i);
                store(c, all);
                return;
            }
        }
    }

    private static int indexOf(JSONArray videos, String videoId) {
        for (int i = 0; i < videos.length(); i++) {
            JSONObject v = videos.optJSONObject(i);
            if (v != null && videoId.equals(v.optString("v"))) {
                return i;
            }
        }
        return -1;
    }

    // ------------------------------------------------------------------------------ reads

    /** Every phone playlist as (playlistId, name), oldest first. */
    public static synchronized List<Pair<String, String>> all(Context c) {
        JSONArray all = load(c);
        List<Pair<String, String>> result = new ArrayList<>();
        for (int i = 0; i < all.length(); i++) {
            JSONObject p = all.optJSONObject(i);
            if (p != null) {
                result.add(new Pair<>(PREFIX + p.optString("id"), p.optString("name")));
            }
        }
        return result;
    }

    /** The ids of the playlists that hold the video. */
    public static synchronized Set<String> holding(Context c, String videoId) {
        Set<String> ids = new HashSet<>();
        JSONArray all = load(c);
        for (int i = 0; i < all.length(); i++) {
            JSONObject p = all.optJSONObject(i);
            if (p != null && indexOf(videosOf(p), videoId) != -1) {
                ids.add(PREFIX + p.optString("id"));
            }
        }
        return ids;
    }

    /** A playlist's videos, in its order (added last at the end, unless reordered), as plain video cards. */
    public static synchronized List<Video> videos(Context c, String playlistId) {
        List<Video> result = new ArrayList<>();
        JSONObject p = find(load(c), playlistId);
        if (p == null) {
            return result;
        }
        JSONArray videos = videosOf(p);
        for (int i = 0; i < videos.length(); i++) {
            JSONObject o = videos.optJSONObject(i);
            if (o == null || o.optString("v").isEmpty()) {
                continue;
            }
            Video video = new Video();
            video.videoId = o.optString("v");
            video.title = o.optString("t", null);
            video.author = o.optString("a", null);
            String second = o.optString("s", null);
            video.secondTitle = second != null ? second : video.author;
            video.channelId = o.optString("ch", null);
            video.cardImageUrl = o.optString("img", null);
            if (video.cardImageUrl == null) {
                video.cardImageUrl = "https://i.ytimg.com/vi/" + video.videoId + "/hqdefault.jpg";
            }
            result.add(video);
        }
        return result;
    }

    /** The card pinned to the You page for a phone playlist. */
    public static Video card(String playlistId, String name, @Nullable String imageUrl) {
        Video card = new Video();
        card.playlistId = playlistId;
        card.title = name;
        card.cardImageUrl = imageUrl;
        return card;
    }
}
