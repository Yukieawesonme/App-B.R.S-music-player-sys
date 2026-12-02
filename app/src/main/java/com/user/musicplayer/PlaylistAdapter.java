package com.user.musicplayer;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.TextView;

import java.util.List;

public class PlaylistAdapter extends BaseAdapter {
    public interface OnPlaylistActionListener {
        void onPlaylistClick(Playlist playlist);
        void onDeletePlaylistClick(Playlist playlist);
    }

    private final Context context;
    private final List<Playlist> playlists;
    private final OnPlaylistActionListener listener;

    public PlaylistAdapter(Context context, List<Playlist> playlists, OnPlaylistActionListener listener) {
        this.context = context;
        this.playlists = playlists;
        this.listener = listener;
    }

    @Override
    public int getCount() {
        return playlists.size();
    }

    @Override
    public Object getItem(int position) {
        return playlists.get(position);
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        View view = convertView;
        if (view == null) {
            view = LayoutInflater.from(context).inflate(R.layout.item_playlist, parent, false);
        }

        final Playlist playlist = playlists.get(position);
        TextView tvName = view.findViewById(R.id.tvPlaylistName);
        TextView tvCount = view.findViewById(R.id.tvPlaylistCount);
        Button btnDelete = view.findViewById(R.id.btnDeletePlaylist);

        tvName.setText(playlist.getName());
        int count = playlist.getSongIds().size();
        tvCount.setText(count + (count == 1 ? " música" : " músicas"));

        view.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (listener != null) {
                    listener.onPlaylistClick(playlist);
                }
            }
        });

        btnDelete.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (listener != null) {
                    listener.onDeletePlaylistClick(playlist);
                }
            }
        });

        return view;
    }
}
