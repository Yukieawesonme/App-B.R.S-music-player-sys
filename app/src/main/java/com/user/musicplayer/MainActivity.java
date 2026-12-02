package com.user.musicplayer;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentResolver;
import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.ArrayAdapter;
import android.widget.AdapterView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

public class MainActivity extends Activity {
    private static final int REQ_AUDIO_PERMISSION = 1001;
    private static final long MIN_DURATION_MS = 120_000L; // 2 minutos mínimos
    private static final String PREFS_LIB = "brs_library_prefs";
    private static final String KEY_SORT_MODE = "sort_mode";
    private static final String KEY_SHUFFLE = "shuffle_enabled";
    private static final String KEY_CUSTOM_FOLDERS = "custom_folders";

    private static final int SORT_RECENT = 0;
    private static final int SORT_TITLE = 1;
    private static final int SORT_ARTIST = 2;
    private static final int SORT_DURATION = 3;

    private LinearLayout layoutPermission;
    private ListView listSongs;
    private ListView listPlaylists;
    private TextView tvEmpty;
    private Button tabLibrary;
    private Button tabPlaylists;
    private Button btnNewPlaylist;
    private Button btnGrantPermission;
    private LinearLayout libraryToolbar;
    private TextView tvLibraryFilterInfo;
    private Button btnSortSongs;
    private Button btnFolders;

    private TextView tvNowPlayingTitle;
    private TextView tvNowPlayingArtist;
    private TextView tvEqStatus;
    private ImageButton btnEqualizer;
    private ImageButton btnShuffle;
    private ImageButton btnPrev;
    private ImageButton btnPlayPause;
    private ImageButton btnNext;
    private SeekBar seekBar;

    private final List<Song> allSongs = new ArrayList<>();
    private final List<Song> activeQueue = new ArrayList<>();
    private final Set<String> customFolders = new LinkedHashSet<>();
    private SongAdapter songAdapter;
    private PlaylistAdapter playlistAdapter;
    private PlaylistManager playlistManager;
    private EqualizerManager equalizerManager;
    private SharedPreferences libPrefs;
    private final Random random = new Random();

    private MediaPlayer mediaPlayer;
    private int currentIndex = -1;
    private boolean showingPlaylists = false;
    private boolean shuffleEnabled = false;
    private int sortMode = SORT_RECENT;
    private String selectedFolderFilter = null; // null = todas as pastas

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable updateSeekRunnable = new Runnable() {
        @Override
        public void run() {
            if (mediaPlayer != null && mediaPlayer.isPlaying()) {
                seekBar.setProgress(mediaPlayer.getCurrentPosition());
                handler.postDelayed(this, 500);
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        playlistManager = new PlaylistManager(this);
        equalizerManager = new EqualizerManager(this);
        libPrefs = getSharedPreferences(PREFS_LIB, MODE_PRIVATE);
        sortMode = libPrefs.getInt(KEY_SORT_MODE, SORT_RECENT);
        shuffleEnabled = libPrefs.getBoolean(KEY_SHUFFLE, false);
        Set<String> savedFolders = libPrefs.getStringSet(KEY_CUSTOM_FOLDERS, null);
        if (savedFolders != null) {
            customFolders.addAll(savedFolders);
        }
        bindViews();
        setupAdapters();
        setupListeners();
        updateShuffleButtonUI();
        tvEqStatus.setText(equalizerManager.getStatusLabel());
        checkPermissionAndLoad();
    }

    private void bindViews() {
        layoutPermission = findViewById(R.id.layoutPermission);
        listSongs = findViewById(R.id.listSongs);
        listPlaylists = findViewById(R.id.listPlaylists);
        tvEmpty = findViewById(R.id.tvEmpty);
        tabLibrary = findViewById(R.id.tabLibrary);
        tabPlaylists = findViewById(R.id.tabPlaylists);
        btnNewPlaylist = findViewById(R.id.btnNewPlaylist);
        btnGrantPermission = findViewById(R.id.btnGrantPermission);
        libraryToolbar = findViewById(R.id.libraryToolbar);
        tvLibraryFilterInfo = findViewById(R.id.tvLibraryFilterInfo);
        btnSortSongs = findViewById(R.id.btnSortSongs);
        btnFolders = findViewById(R.id.btnFolders);

        tvNowPlayingTitle = findViewById(R.id.tvNowPlayingTitle);
        tvNowPlayingArtist = findViewById(R.id.tvNowPlayingArtist);
        tvEqStatus = findViewById(R.id.tvEqStatus);
        btnEqualizer = findViewById(R.id.btnEqualizer);
        btnShuffle = findViewById(R.id.btnShuffle);
        btnPrev = findViewById(R.id.btnPrev);
        btnPlayPause = findViewById(R.id.btnPlayPause);
        btnNext = findViewById(R.id.btnNext);
        seekBar = findViewById(R.id.seekBar);
    }

    private void setupAdapters() {
        songAdapter = new SongAdapter(this, activeQueue, new SongAdapter.OnSongActionListener() {
            @Override
            public void onSongClick(int position) {
                playSongAt(position);
            }

            @Override
            public void onAddToPlaylistClick(Song song) {
                showAddToPlaylistDialog(song);
            }
        });
        listSongs.setAdapter(songAdapter);

        playlistAdapter = new PlaylistAdapter(this, playlistManager.getPlaylists(), new PlaylistAdapter.OnPlaylistActionListener() {
            @Override
            public void onPlaylistClick(Playlist playlist) {
                openPlaylist(playlist);
            }

            @Override
            public void onDeletePlaylistClick(Playlist playlist) {
                playlistManager.deletePlaylist(playlist.getId());
                playlistAdapter.notifyDataSetChanged();
                updateEmptyState();
            }
        });
        listPlaylists.setAdapter(playlistAdapter);
    }

    private void setupListeners() {
        View.OnClickListener eqClickListener = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showEqualizerDialog();
            }
        };
        btnEqualizer.setOnClickListener(eqClickListener);
        tvEqStatus.setOnClickListener(eqClickListener);

        btnGrantPermission.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                requestAudioPermission();
            }
        });

        tabLibrary.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showingPlaylists = false;
                applyLibraryFilterAndSort();
                updateTabUI();
            }
        });

        btnSortSongs.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showSortDialog();
            }
        });

        btnFolders.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showFoldersDialog();
            }
        });

        btnShuffle.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                shuffleEnabled = !shuffleEnabled;
                libPrefs.edit().putBoolean(KEY_SHUFFLE, shuffleEnabled).apply();
                updateShuffleButtonUI();
                Toast.makeText(MainActivity.this,
                        shuffleEnabled ? "Modo aleatório ativado" : "Modo aleatório desativado",
                        Toast.LENGTH_SHORT).show();
            }
        });

        tabPlaylists.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showingPlaylists = true;
                playlistAdapter.notifyDataSetChanged();
                updateTabUI();
            }
        });

        btnNewPlaylist.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showCreatePlaylistDialog();
            }
        });

        btnPlayPause.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                togglePlayPause();
            }
        });

        btnNext.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                playNext();
            }
        });

        btnPrev.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                playPrevious();
            }
        });

        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                if (fromUser && mediaPlayer != null) {
                    mediaPlayer.seekTo(progress);
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar sb) {}

            @Override
            public void onStopTrackingTouch(SeekBar sb) {}
        });
    }

    private String getRequiredPermission() {
        if (Build.VERSION.SDK_INT >= 33) {
            return "android.permission.READ_MEDIA_AUDIO";
        }
        return Manifest.permission.READ_EXTERNAL_STORAGE;
    }

    private void checkPermissionAndLoad() {
        String perm = getRequiredPermission();
        if (checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED) {
            layoutPermission.setVisibility(View.GONE);
            loadLocalSongs();
        } else {
            layoutPermission.setVisibility(View.VISIBLE);
            listSongs.setVisibility(View.GONE);
            listPlaylists.setVisibility(View.GONE);
            tvEmpty.setVisibility(View.GONE);
            requestAudioPermission();
        }
    }

    private void requestAudioPermission() {
        requestPermissions(new String[]{getRequiredPermission()}, REQ_AUDIO_PERMISSION);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_AUDIO_PERMISSION) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                layoutPermission.setVisibility(View.GONE);
                loadLocalSongs();
            } else {
                layoutPermission.setVisibility(View.VISIBLE);
                Toast.makeText(this, "Permissão necessária para acessar músicas.", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void loadLocalSongs() {
        allSongs.clear();
        Set<String> seenPaths = new LinkedHashSet<>();
        ContentResolver resolver = getContentResolver();
        Uri uri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI;
        String selection = MediaStore.Audio.Media.IS_MUSIC + " != 0 AND "
                + MediaStore.Audio.Media.DURATION + " >= ?";
        String[] selectionArgs = {String.valueOf(MIN_DURATION_MS)};
        String[] projection = {
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.DATA,
                MediaStore.Audio.Media.DURATION,
                MediaStore.Audio.Media.DATE_ADDED
        };

        Cursor cursor = resolver.query(uri, projection, selection, selectionArgs,
                MediaStore.Audio.Media.DATE_ADDED + " DESC");
        if (cursor != null) {
            int idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID);
            int titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE);
            int artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST);
            int dataCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA);
            int durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION);
            int dateCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED);

            while (cursor.moveToNext()) {
                long id = cursor.getLong(idCol);
                String title = cursor.getString(titleCol);
                String artist = cursor.getString(artistCol);
                String path = cursor.getString(dataCol);
                long duration = cursor.getLong(durCol);
                long dateAdded = cursor.getLong(dateCol);
                if (duration >= MIN_DURATION_MS && path != null && !seenPaths.contains(path)) {
                    seenPaths.add(path);
                    allSongs.add(new Song(id, title, artist, path, duration, dateAdded));
                }
            }
            cursor.close();
        }

        // Carrega também faixas de pastas adicionadas manualmente pelo usuário
        for (String folderPath : customFolders) {
            scanCustomFolder(new File(folderPath), seenPaths);
        }

        applyLibraryFilterAndSort();
        updateTabUI();
    }

    private void scanCustomFolder(File dir, Set<String> seenPaths) {
        if (dir == null || !dir.exists() || !dir.isDirectory()) return;
        File[] files = dir.listFiles();
        if (files == null) return;
        for (File f : files) {
            if (f.isDirectory()) {
                scanCustomFolder(f, seenPaths);
            } else if (isAudioFile(f.getName())) {
                String path = f.getAbsolutePath();
                if (seenPaths.contains(path)) continue;
                long duration = readAudioDuration(path);
                if (duration >= MIN_DURATION_MS) {
                    seenPaths.add(path);
                    String name = f.getName();
                    int dot = name.lastIndexOf('.');
                    String title = dot > 0 ? name.substring(0, dot) : name;
                    long id = Math.abs((long) path.hashCode());
                    long dateAdded = f.lastModified() / 1000L;
                    allSongs.add(new Song(id, title, "Pasta local", path, duration, dateAdded));
                }
            }
        }
    }

    private boolean isAudioFile(String name) {
        String lower = name.toLowerCase();
        return lower.endsWith(".mp3") || lower.endsWith(".m4a") || lower.endsWith(".aac")
                || lower.endsWith(".flac") || lower.endsWith(".wav") || lower.endsWith(".ogg")
                || lower.endsWith(".opus");
    }

    private long readAudioDuration(String path) {
        android.media.MediaMetadataRetriever mmr = new android.media.MediaMetadataRetriever();
        try {
            mmr.setDataSource(path);
            String durStr = mmr.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION);
            return durStr != null ? Long.parseLong(durStr) : 0L;
        } catch (Exception e) {
            return 0L;
        } finally {
            try {
                mmr.release();
            } catch (Exception ignored) {}
        }
    }

    private void applyLibraryFilterAndSort() {
        activeQueue.clear();
        for (Song s : allSongs) {
            if (selectedFolderFilter == null || selectedFolderFilter.equals(s.getFolderPath())) {
                activeQueue.add(s);
            }
        }

        Collections.sort(activeQueue, new Comparator<Song>() {
            @Override
            public int compare(Song a, Song b) {
                switch (sortMode) {
                    case SORT_TITLE:
                        return safeStr(a.getTitle()).compareToIgnoreCase(safeStr(b.getTitle()));
                    case SORT_ARTIST:
                        return safeStr(a.getArtist()).compareToIgnoreCase(safeStr(b.getArtist()));
                    case SORT_DURATION:
                        return Long.compare(b.getDurationMs(), a.getDurationMs());
                    case SORT_RECENT:
                    default:
                        return Long.compare(b.getDateAdded(), a.getDateAdded());
                }
            }
        });

        updateLibraryFilterLabel();
        songAdapter.notifyDataSetChanged();
        updateEmptyState();
    }

    private String safeStr(String s) {
        return s == null ? "" : s;
    }

    private void updateLibraryFilterLabel() {
        String sortLabel;
        switch (sortMode) {
            case SORT_TITLE:
                sortLabel = "A-Z";
                break;
            case SORT_ARTIST:
                sortLabel = "Artista";
                break;
            case SORT_DURATION:
                sortLabel = "Duração";
                break;
            case SORT_RECENT:
            default:
                sortLabel = "Recentes";
                break;
        }
        String folderLabel = "Todas";
        if (selectedFolderFilter != null) {
            File f = new File(selectedFolderFilter);
            folderLabel = f.getName().isEmpty() ? selectedFolderFilter : f.getName();
        }
        tvLibraryFilterInfo.setText("2+ min • " + sortLabel + " • " + folderLabel + " (" + activeQueue.size() + ")");
    }

    private void updateShuffleButtonUI() {
        if (btnShuffle == null) return;
        btnShuffle.setAlpha(shuffleEnabled ? 1.0f : 0.45f);
        btnShuffle.setColorFilter(getColor(shuffleEnabled ? R.color.accent_secondary : R.color.text_secondary));
    }

    private void updateTabUI() {
        if (layoutPermission.getVisibility() == View.VISIBLE) {
            return;
        }
        if (showingPlaylists) {
            tabPlaylists.setTextColor(getColor(R.color.accent_secondary));
            tabLibrary.setTextColor(getColor(R.color.text_secondary));
            btnNewPlaylist.setVisibility(View.VISIBLE);
            libraryToolbar.setVisibility(View.GONE);
            listSongs.setVisibility(View.GONE);
            listPlaylists.setVisibility(View.VISIBLE);
        } else {
            tabLibrary.setTextColor(getColor(R.color.accent_secondary));
            tabPlaylists.setTextColor(getColor(R.color.text_secondary));
            btnNewPlaylist.setVisibility(View.GONE);
            libraryToolbar.setVisibility(View.VISIBLE);
            listPlaylists.setVisibility(View.GONE);
            listSongs.setVisibility(View.VISIBLE);
        }
        updateEmptyState();
    }

    private void updateEmptyState() {
        if (layoutPermission.getVisibility() == View.VISIBLE) {
            tvEmpty.setVisibility(View.GONE);
            return;
        }
        if (showingPlaylists) {
            if (playlistManager.getPlaylists().isEmpty()) {
                tvEmpty.setText(R.string.no_playlists);
                tvEmpty.setVisibility(View.VISIBLE);
            } else {
                tvEmpty.setVisibility(View.GONE);
            }
        } else {
            if (activeQueue.isEmpty()) {
                tvEmpty.setText(R.string.no_music_found);
                tvEmpty.setVisibility(View.VISIBLE);
            } else {
                tvEmpty.setVisibility(View.GONE);
            }
        }
    }

    private void playSongAt(int index) {
        if (index < 0 || index >= activeQueue.size()) {
            return;
        }
        currentIndex = index;
        Song song = activeQueue.get(index);

        if (mediaPlayer != null) {
            mediaPlayer.release();
            mediaPlayer = null;
        }

        mediaPlayer = new MediaPlayer();
        try {
            mediaPlayer.setDataSource(song.getPath());
            mediaPlayer.prepare();
            equalizerManager.attachToSession(mediaPlayer.getAudioSessionId(), song);
            tvEqStatus.setText(equalizerManager.getStatusLabel());
            mediaPlayer.start();

            tvNowPlayingTitle.setText(song.getTitle());
            tvNowPlayingArtist.setText(song.getArtist());
            btnPlayPause.setImageResource(R.drawable.ic_pause);
            seekBar.setMax(mediaPlayer.getDuration());
            seekBar.setProgress(0);
            handler.post(updateSeekRunnable);

            mediaPlayer.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                @Override
                public void onCompletion(MediaPlayer mp) {
                    playNext();
                }
            });
        } catch (IOException e) {
            Toast.makeText(this, "Erro ao reproduzir música.", Toast.LENGTH_SHORT).show();
        }
    }

    private void togglePlayPause() {
        if (mediaPlayer == null) {
            if (!activeQueue.isEmpty()) {
                playSongAt(0);
            }
            return;
        }
        if (mediaPlayer.isPlaying()) {
            mediaPlayer.pause();
            btnPlayPause.setImageResource(R.drawable.ic_play);
        } else {
            mediaPlayer.start();
            btnPlayPause.setImageResource(R.drawable.ic_pause);
            handler.post(updateSeekRunnable);
        }
    }

    private void playNext() {
        if (activeQueue.isEmpty()) return;
        if (shuffleEnabled && activeQueue.size() > 1) {
            int next = currentIndex;
            while (next == currentIndex) {
                next = random.nextInt(activeQueue.size());
            }
            playSongAt(next);
            return;
        }
        int next = (currentIndex + 1) % activeQueue.size();
        playSongAt(next);
    }

    private void playPrevious() {
        if (activeQueue.isEmpty()) return;
        if (shuffleEnabled && activeQueue.size() > 1) {
            int prev = currentIndex;
            while (prev == currentIndex) {
                prev = random.nextInt(activeQueue.size());
            }
            playSongAt(prev);
            return;
        }
        int prev = (currentIndex - 1 + activeQueue.size()) % activeQueue.size();
        playSongAt(prev);
    }

    private void showSortDialog() {
        final String[] options = {
                "Adicionado recentemente",
                "Título (A-Z)",
                "Artista (A-Z)",
                "Maior duração"
        };
        new AlertDialog.Builder(this)
                .setTitle("Organizar biblioteca")
                .setSingleChoiceItems(options, sortMode, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        sortMode = which;
                        libPrefs.edit().putInt(KEY_SORT_MODE, sortMode).apply();
                        applyLibraryFilterAndSort();
                        dialog.dismiss();
                    }
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void showFoldersDialog() {
        Set<String> folderSet = new LinkedHashSet<>();
        for (Song s : allSongs) {
            String fp = s.getFolderPath();
            if (!fp.isEmpty()) {
                folderSet.add(fp);
            }
        }
        folderSet.addAll(customFolders);

        final List<String> folderPaths = new ArrayList<>(folderSet);
        String[] items = new String[folderPaths.size() + 1];
        items[0] = "Todas as pastas (" + allSongs.size() + " faixas)";
        for (int i = 0; i < folderPaths.size(); i++) {
            String fp = folderPaths.get(i);
            File f = new File(fp);
            String name = f.getName().isEmpty() ? fp : f.getName();
            items[i + 1] = name + " — " + fp;
        }

        new AlertDialog.Builder(this)
                .setTitle("Pastas da Biblioteca")
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        if (which == 0) {
                            selectedFolderFilter = null;
                        } else {
                            selectedFolderFilter = folderPaths.get(which - 1);
                        }
                        applyLibraryFilterAndSort();
                    }
                })
                .setPositiveButton("Adicionar pasta", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        showAddFolderPathDialog();
                    }
                })
                .setNegativeButton("Fechar", null)
                .show();
    }

    private void showAddFolderPathDialog() {
        final EditText input = new EditText(this);
        input.setHint("/storage/emulated/0/Music");
        input.setText("/storage/emulated/0/Music");
        new AlertDialog.Builder(this)
                .setTitle("Adicionar pasta de músicas")
                .setMessage("Informe o caminho da pasta (apenas faixas com 2+ min serão exibidas):")
                .setView(input)
                .setPositiveButton("Adicionar", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        String path = input.getText().toString().trim();
                        if (path.isEmpty()) return;
                        File dir = new File(path);
                        if (!dir.exists() || !dir.isDirectory()) {
                            Toast.makeText(MainActivity.this, "Pasta não encontrada.", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        customFolders.add(dir.getAbsolutePath());
                        libPrefs.edit().putStringSet(KEY_CUSTOM_FOLDERS, new LinkedHashSet<>(customFolders)).apply();
                        selectedFolderFilter = dir.getAbsolutePath();
                        loadLocalSongs();
                        Toast.makeText(MainActivity.this, "Pasta adicionada à biblioteca!", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void showCreatePlaylistDialog() {
        final EditText input = new EditText(this);
        input.setHint("Nome da playlist");
        new AlertDialog.Builder(this)
                .setTitle("Nova Playlist")
                .setView(input)
                .setPositiveButton("Criar", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        String name = input.getText().toString().trim();
                        if (!name.isEmpty()) {
                            playlistManager.createPlaylist(name);
                            playlistAdapter.notifyDataSetChanged();
                            updateEmptyState();
                        }
                    }
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void showAddToPlaylistDialog(final Song song) {
        final List<Playlist> playlists = playlistManager.getPlaylists();
        if (playlists.isEmpty()) {
            Toast.makeText(this, "Crie uma playlist primeiro na aba Playlists.", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] names = new String[playlists.size()];
        for (int i = 0; i < playlists.size(); i++) {
            names[i] = playlists.get(i).getName();
        }
        new AlertDialog.Builder(this)
                .setTitle("Adicionar à Playlist")
                .setItems(names, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        Playlist selected = playlists.get(which);
                        playlistManager.addSongToPlaylist(selected.getId(), song.getId());
                        playlistAdapter.notifyDataSetChanged();
                        Toast.makeText(MainActivity.this, "Adicionada a " + selected.getName(), Toast.LENGTH_SHORT).show();
                    }
                })
                .show();
    }

    private void openPlaylist(Playlist playlist) {
        List<Song> filtered = new ArrayList<>();
        for (Long id : playlist.getSongIds()) {
            for (Song s : allSongs) {
                if (s.getId() == id) {
                    filtered.add(s);
                    break;
                }
            }
        }
        if (filtered.isEmpty()) {
            Toast.makeText(this, "Playlist vazia.", Toast.LENGTH_SHORT).show();
            return;
        }
        showingPlaylists = false;
        activeQueue.clear();
        activeQueue.addAll(filtered);
        songAdapter.notifyDataSetChanged();
        updateTabUI();
        playSongAt(0);
    }

    private void showEqualizerDialog() {
        ScrollView scrollView = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (16 * getResources().getDisplayMetrics().density);
        root.setPadding(pad, pad, pad, pad);
        scrollView.addView(root);

        final TextView tvProfileInfo = new TextView(this);
        tvProfileInfo.setText(equalizerManager.getStatusLabel());
        tvProfileInfo.setTextSize(14f);
        tvProfileInfo.setPadding(0, 0, 0, pad / 2);
        root.addView(tvProfileInfo);

        final CheckBox cbAuto = new CheckBox(this);
        cbAuto.setText("Equalização automática (por faixa)");
        cbAuto.setChecked(equalizerManager.isAutoMode());
        root.addView(cbAuto);

        final CheckBox cbLimiter = new CheckBox(this);
        cbLimiter.setText("Proteção Anti-Estouro (Limiter + Headroom)");
        cbLimiter.setChecked(equalizerManager.isAntiClippingEnabled());
        root.addView(cbLimiter);

        final CheckBox cbDolby = new CheckBox(this);
        cbDolby.setText("Dolby Atmos (Áudio Espacial 3D)");
        cbDolby.setChecked(equalizerManager.isAtmosEnabled());
        root.addView(cbDolby);

        TextView tvDolbyModeLabel = new TextView(this);
        tvDolbyModeLabel.setText("Modo Dolby Atmos:");
        tvDolbyModeLabel.setPadding(0, pad / 3, 0, 4);
        root.addView(tvDolbyModeLabel);

        final Spinner spinnerDolbyMode = new Spinner(this);
        ArrayAdapter<String> dolbyAdapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                EqualizerManager.ATMOS_MODES
        );
        dolbyAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerDolbyMode.setAdapter(dolbyAdapter);
        String currentDolbyMode = equalizerManager.getAtmosMode();
        for (int i = 0; i < EqualizerManager.ATMOS_MODES.length; i++) {
            if (EqualizerManager.ATMOS_MODES[i].equals(currentDolbyMode)) {
                spinnerDolbyMode.setSelection(i, false);
                break;
            }
        }
        root.addView(spinnerDolbyMode);

        final TextView tvDolbyStrengthLabel = new TextView(this);
        tvDolbyStrengthLabel.setPadding(0, pad / 3, 0, 0);
        short currentDolbyStrength = equalizerManager.getAtmosVirtualizerStrength();
        tvDolbyStrengthLabel.setText("Imersão Espacial Atmos: " + (currentDolbyStrength / 10) + "%");
        root.addView(tvDolbyStrengthLabel);

        final SeekBar sbDolbyStrength = new SeekBar(this);
        sbDolbyStrength.setMax(1000);
        sbDolbyStrength.setProgress(currentDolbyStrength);
        root.addView(sbDolbyStrength);

        TextView tvPresetLabel = new TextView(this);
        tvPresetLabel.setText("Perfil / Preset:");
        tvPresetLabel.setPadding(0, pad / 2, 0, 4);
        root.addView(tvPresetLabel);

        final Spinner spinnerPreset = new Spinner(this);
        ArrayAdapter<String> presetAdapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                EqualizerManager.PRESETS
        );
        presetAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerPreset.setAdapter(presetAdapter);

        String currentProfile = equalizerManager.getActiveProfileName();
        for (int i = 0; i < EqualizerManager.PRESETS.length; i++) {
            if (EqualizerManager.PRESETS[i].equals(currentProfile)) {
                spinnerPreset.setSelection(i, false);
                break;
            }
        }
        root.addView(spinnerPreset);

        final short numBands = equalizerManager.getNumBands();
        final short minLevel = equalizerManager.getMinLevel();
        final short maxLevel = equalizerManager.getMaxLevel();
        final int range = Math.max(1, maxLevel - minLevel);
        final SeekBar[] bandSeekBars = new SeekBar[numBands];
        final TextView[] bandValueLabels = new TextView[numBands];
        final boolean[] updatingUI = {false};

        for (short i = 0; i < numBands; i++) {
            final short bandIndex = i;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(0, pad / 2, 0, 0);

            final TextView label = new TextView(this);
            short level = equalizerManager.getBandLevel(bandIndex);
            label.setText(equalizerManager.getBandFreqLabel(bandIndex) + ": " + (level / 100) + " dB");
            bandValueLabels[i] = label;
            row.addView(label);

            SeekBar sb = new SeekBar(this);
            sb.setMax(range);
            sb.setProgress(level - minLevel);
            bandSeekBars[i] = sb;
            row.addView(sb);

            sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                    if (!fromUser || updatingUI[0]) return;
                    short newLevel = (short) (minLevel + progress);
                    equalizerManager.setBandLevel(bandIndex, newLevel);
                    label.setText(equalizerManager.getBandFreqLabel(bandIndex) + ": " + (newLevel / 100) + " dB");
                    updatingUI[0] = true;
                    cbAuto.setChecked(false);
                    spinnerPreset.setSelection(EqualizerManager.PRESETS.length - 1, false);
                    updatingUI[0] = false;
                    tvProfileInfo.setText(equalizerManager.getStatusLabel());
                    tvEqStatus.setText(equalizerManager.getStatusLabel());
                }

                @Override
                public void onStartTrackingTouch(SeekBar seekBar) {}

                @Override
                public void onStopTrackingTouch(SeekBar seekBar) {}
            });

            root.addView(row);
        }

        final TextView tvBassLabel = new TextView(this);
        tvBassLabel.setPadding(0, pad / 2, 0, 0);
        short currentBass = equalizerManager.getBassBoostStrength();
        tvBassLabel.setText("Reforço de Graves (Bass Boost): " + (currentBass / 10) + "%");
        root.addView(tvBassLabel);

        final SeekBar sbBass = new SeekBar(this);
        sbBass.setMax(1000);
        sbBass.setProgress(currentBass);
        root.addView(sbBass);

        sbBass.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (!fromUser || updatingUI[0]) return;
                equalizerManager.setBassBoostStrength((short) progress);
                tvBassLabel.setText("Reforço de Graves (Bass Boost): " + (progress / 10) + "%");
                updatingUI[0] = true;
                cbAuto.setChecked(false);
                spinnerPreset.setSelection(EqualizerManager.PRESETS.length - 1, false);
                updatingUI[0] = false;
                tvProfileInfo.setText(equalizerManager.getStatusLabel());
                tvEqStatus.setText(equalizerManager.getStatusLabel());
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        final Runnable refreshSliders = new Runnable() {
            @Override
            public void run() {
                updatingUI[0] = true;
                for (short i = 0; i < numBands; i++) {
                    short lvl = equalizerManager.getBandLevel(i);
                    bandSeekBars[i].setProgress(lvl - minLevel);
                    bandValueLabels[i].setText(equalizerManager.getBandFreqLabel(i) + ": " + (lvl / 100) + " dB");
                }
                short bass = equalizerManager.getBassBoostStrength();
                sbBass.setProgress(bass);
                tvBassLabel.setText("Reforço de Graves (Bass Boost): " + (bass / 10) + "%");
                short dolbyStr = equalizerManager.getAtmosVirtualizerStrength();
                sbDolbyStrength.setProgress(dolbyStr);
                tvDolbyStrengthLabel.setText("Imersão Espacial Atmos: " + (dolbyStr / 10) + "%");
                tvProfileInfo.setText(equalizerManager.getStatusLabel());
                tvEqStatus.setText(equalizerManager.getStatusLabel());
                updatingUI[0] = false;
            }
        };

        cbLimiter.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                if (updatingUI[0]) return;
                equalizerManager.setAntiClippingEnabled(isChecked);
                refreshSliders.run();
            }
        });

        cbDolby.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                if (updatingUI[0]) return;
                equalizerManager.setAtmosEnabled(isChecked);
                refreshSliders.run();
            }
        });

        spinnerDolbyMode.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            private boolean firstCall = true;

            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (firstCall) {
                    firstCall = false;
                    return;
                }
                if (updatingUI[0]) return;
                equalizerManager.setAtmosMode(EqualizerManager.ATMOS_MODES[position]);
                refreshSliders.run();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });

        sbDolbyStrength.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (!fromUser || updatingUI[0]) return;
                equalizerManager.setAtmosVirtualizerStrength((short) progress);
                tvDolbyStrengthLabel.setText("Imersão Espacial Atmos: " + (progress / 10) + "%");
                tvProfileInfo.setText(equalizerManager.getStatusLabel());
                tvEqStatus.setText(equalizerManager.getStatusLabel());
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        cbAuto.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                if (updatingUI[0]) return;
                Song currentSong = (currentIndex >= 0 && currentIndex < activeQueue.size())
                        ? activeQueue.get(currentIndex) : null;
                equalizerManager.setAutoMode(isChecked, currentSong);
                refreshSliders.run();
            }
        });

        spinnerPreset.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            private boolean firstCall = true;

            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (firstCall) {
                    firstCall = false;
                    return;
                }
                if (updatingUI[0]) return;
                String selected = EqualizerManager.PRESETS[position];
                equalizerManager.selectManualPreset(selected);
                updatingUI[0] = true;
                cbAuto.setChecked(false);
                updatingUI[0] = false;
                refreshSliders.run();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });

        new AlertDialog.Builder(this)
                .setTitle("Equalizador B.R.S")
                .setView(scrollView)
                .setPositiveButton("Fechar", null)
                .show();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacks(updateSeekRunnable);
        if (equalizerManager != null) {
            equalizerManager.release();
        }
        if (mediaPlayer != null) {
            mediaPlayer.release();
            mediaPlayer = null;
        }
    }
}
