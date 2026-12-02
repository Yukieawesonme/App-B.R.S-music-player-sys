package com.user.musicplayer;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.TextView;

import java.util.List;

public class SongAdapter extends BaseAdapter {
    public interface OnSongActionListener {
        void onSongClick(int position);
        void onAddToPlaylistClick(Song song);
    }

    private final Context context;
    private final List<Song> songs;
    private final OnSongActionListener listener;

    public SongAdapter(Context context, List<Song> songs, OnSongActionListener listener) {
        this.context = context;
        this.songs = songs;
        this.listener = listener;
    }

    @Override
    public int getCount() {
        return songs.size();
    }

    @Override
    public Object getItem(int position) {
        return songs.get(position);
    }

    @Override
    public long getItemId(int position) {
        return songs.get(position).getId();
    }

    @Override
    public View getView(final int position, View convertView, ViewGroup parent) {
        View view = convertView;
        if (view == null) {
            view = LayoutInflater.from(context).inflate(R.layout.item_song, parent, false);
        }

        final Song song = songs.get(position);
        TextView tvTitle = view.findViewById(R.id.tvSongTitle);
        TextView tvArtist = view.findViewById(R.id.tvSongArtist);
        TextView tvDuration = view.findViewById(R.id.tvSongDuration);
        Button btnAdd = view.findViewById(R.id.btnAddToPlaylist);

        tvTitle.setText(song.getTitle());
        tvArtist.setText(song.getArtist());
        tvDuration.setText(song.getFormattedDuration());

        view.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (listener != null) {
                    listener.onSongClick(position);
                }
            }
        });

        btnAdd.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (listener != null) {
                    listener.onAddToPlaylistClick(song);
                }
            }
        });

        return view;
    }
}
