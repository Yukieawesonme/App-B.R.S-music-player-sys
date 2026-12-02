package com.user.musicplayer;

import java.io.File;

public class Song {
    private final long id;
    private final String title;
    private final String artist;
    private final String path;
    private final long durationMs;
    private final long dateAdded;

    public Song(long id, String title, String artist, String path, long durationMs) {
        this(id, title, artist, path, durationMs, 0L);
    }

    public Song(long id, String title, String artist, String path, long durationMs, long dateAdded) {
        this.id = id;
        this.title = title != null ? title : "Desconhecida";
        this.artist = artist != null ? artist : "Artista desconhecido";
        this.path = path;
        this.durationMs = durationMs;
        this.dateAdded = dateAdded;
    }

    public long getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getArtist() {
        return artist;
    }

    public String getPath() {
        return path;
    }

    public long getDurationMs() {
        return durationMs;
    }

    public long getDateAdded() {
        return dateAdded;
    }

    public String getFolderPath() {
        if (path == null) return "";
        File parent = new File(path).getParentFile();
        return parent != null ? parent.getAbsolutePath() : "";
    }

    public String getFolderName() {
        if (path == null) return "Desconhecida";
        File parent = new File(path).getParentFile();
        return parent != null ? parent.getName() : "Raiz";
    }

    public String getFormattedDuration() {
        long totalSeconds = durationMs / 1000;
        long minutes = totalSeconds / 60;
        long seconds = totalSeconds % 60;
        return String.format("%d:%02d", minutes, seconds);
    }
}
