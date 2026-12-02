package com.user.musicplayer;

import java.util.ArrayList;
import java.util.List;

public class Playlist {
    private final String id;
    private String name;
    private final List<Long> songIds;

    public Playlist(String id, String name) {
        this.id = id;
        this.name = name;
        this.songIds = new ArrayList<>();
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public List<Long> getSongIds() {
        return songIds;
    }

    public void addSong(long songId) {
        if (!songIds.contains(songId)) {
            songIds.add(songId);
        }
    }

    public void removeSong(long songId) {
        songIds.remove(songId);
    }
}
