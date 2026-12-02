package com.user.musicplayer;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class PlaylistManager {
    private static final String PREFS_NAME = "music_player_playlists";
    private static final String KEY_PLAYLISTS = "playlists_json";

    private final SharedPreferences prefs;
    private final List<Playlist> playlists = new ArrayList<>();

    public PlaylistManager(Context context) {
        this.prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        load();
    }

    public List<Playlist> getPlaylists() {
        return playlists;
    }

    public Playlist createPlaylist(String name) {
        Playlist playlist = new Playlist(UUID.randomUUID().toString(), name);
        playlists.add(playlist);
        save();
        return playlist;
    }

    public void deletePlaylist(String id) {
        for (int i = 0; i < playlists.size(); i++) {
            if (playlists.get(i).getId().equals(id)) {
                playlists.remove(i);
                save();
                return;
            }
        }
    }

    public void addSongToPlaylist(String playlistId, long songId) {
        for (Playlist p : playlists) {
            if (p.getId().equals(playlistId)) {
                p.addSong(songId);
                save();
                return;
            }
        }
    }

    private void load() {
        playlists.clear();
        String raw = prefs.getString(KEY_PLAYLISTS, "[]");
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.getJSONObject(i);
                Playlist p = new Playlist(obj.getString("id"), obj.getString("name"));
                JSONArray ids = obj.optJSONArray("songIds");
                if (ids != null) {
                    for (int j = 0; j < ids.length(); j++) {
                        p.addSong(ids.getLong(j));
                    }
                }
                playlists.add(p);
            }
        } catch (JSONException ignored) {
        }
    }

    private void save() {
        JSONArray arr = new JSONArray();
        for (Playlist p : playlists) {
            try {
                JSONObject obj = new JSONObject();
                obj.put("id", p.getId());
                obj.put("name", p.getName());
                JSONArray ids = new JSONArray();
                for (Long id : p.getSongIds()) {
                    ids.put(id);
                }
                obj.put("songIds", ids);
                arr.put(obj);
            } catch (JSONException ignored) {
            }
        }
        prefs.edit().putString(KEY_PLAYLISTS, arr.toString()).apply();
    }
}
