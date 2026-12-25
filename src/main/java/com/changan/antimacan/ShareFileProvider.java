package com.changan.antimacan;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;

/**
 * Минимальный read-only ContentProvider для безопасной отправки сгенерированной карточки статистики
 * через Intent.ACTION_SEND без внешних зависимостей (androidx FileProvider) и без прав на хранилище.
 */
public final class ShareFileProvider extends ContentProvider {
    public static final String AUTHORITY = "com.changan.antimacan.shareprovider";
    public static final String STATS_FILE_NAME = "antimacan-stats.png";

    public static File getShareDir(Context ctx) {
        File dir = new File(ctx.getCacheDir(), "share");
        if (!dir.exists()) {
            //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
        }
        return dir;
    }

    public static Uri buildStatsUri() {
        return new Uri.Builder()
                .scheme("content")
                .authority(AUTHORITY)
                .appendPath(STATS_FILE_NAME)
                .build();
    }

    @Override
    public boolean onCreate() {
        return true;
    }

    private File resolveSafeFile(Uri uri) throws FileNotFoundException {
        Context ctx = getContext();
        if (ctx == null || uri == null) {
            throw new FileNotFoundException("Контекст недоступен");
        }
        String name = uri.getLastPathSegment();
        if (!STATS_FILE_NAME.equals(name)) {
            throw new FileNotFoundException("Недопустимое имя файла");
        }
        File root = getShareDir(ctx);
        File target = new File(root, name);
        try {
            String rootCanon = root.getCanonicalPath();
            String targetCanon = target.getCanonicalPath();
            if (!targetCanon.startsWith(rootCanon + File.separator)) {
                throw new FileNotFoundException("Нарушение границы каталога");
            }
        } catch (IOException e) {
            throw new FileNotFoundException("Ошибка проверки пути");
        }
        return target;
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        if (mode != null && mode.contains("w")) {
            throw new SecurityException("Запись запрещена");
        }
        File f = resolveSafeFile(uri);
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override
    public String getType(Uri uri) {
        return "image/png";
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
        try {
            File f = resolveSafeFile(uri);
            MatrixCursor cursor = new MatrixCursor(new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE});
            cursor.addRow(new Object[]{f.getName(), f.length()});
            return cursor;
        } catch (FileNotFoundException e) {
            return null;
        }
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        throw new UnsupportedOperationException("Только чтение");
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        throw new UnsupportedOperationException("Только чтение");
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        throw new UnsupportedOperationException("Только чтение");
    }
}
