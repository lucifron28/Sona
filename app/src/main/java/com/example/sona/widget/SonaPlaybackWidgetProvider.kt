package com.example.sona.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.RemoteViews
import com.example.sona.MainActivity
import com.example.sona.R
import com.example.sona.playback.SonaPlaybackService

class SonaPlaybackWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val preferences = context.getSharedPreferences(WIDGET_PREFS_NAME, Context.MODE_PRIVATE)
        val title = preferences.getString(KEY_WIDGET_TITLE, null) ?: "Nothing playing"
        val artist = preferences.getString(KEY_WIDGET_ARTIST, null) ?: "Tap to open Sona"
        val isPlaying = preferences.getBoolean(KEY_WIDGET_PLAYING, false)
        appWidgetIds.forEach { appWidgetId ->
            appWidgetManager.updateAppWidget(
                appWidgetId,
                buildRemoteViews(context, title, artist, isPlaying),
            )
        }
    }

    companion object {
        const val ACTION_WIDGET_PLAY_PAUSE = "com.example.sona.action.WIDGET_PLAY_PAUSE"
        const val ACTION_WIDGET_NEXT = "com.example.sona.action.WIDGET_NEXT"
        const val ACTION_WIDGET_PREVIOUS = "com.example.sona.action.WIDGET_PREVIOUS"

        private const val WIDGET_PREFS_NAME = "sona_widget_state"
        private const val KEY_WIDGET_TITLE = "widget_title"
        private const val KEY_WIDGET_ARTIST = "widget_artist"
        private const val KEY_WIDGET_PLAYING = "widget_playing"

        fun updateAllWidgets(
            context: Context,
            title: String?,
            artist: String?,
            isPlaying: Boolean,
        ) {
            val resolvedTitle = title?.takeIf { it.isNotBlank() } ?: "Nothing playing"
            val resolvedArtist = artist?.takeIf { it.isNotBlank() } ?: "Tap to open Sona"
            context.getSharedPreferences(WIDGET_PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_WIDGET_TITLE, resolvedTitle)
                .putString(KEY_WIDGET_ARTIST, resolvedArtist)
                .putBoolean(KEY_WIDGET_PLAYING, isPlaying)
                .apply()

            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, SonaPlaybackWidgetProvider::class.java)
            val widgetIds = manager.getAppWidgetIds(component)
            if (widgetIds.isEmpty()) return

            val views = buildRemoteViews(context, resolvedTitle, resolvedArtist, isPlaying)
            widgetIds.forEach { id -> manager.updateAppWidget(id, views) }
        }

        private fun buildRemoteViews(
            context: Context,
            title: String,
            artist: String,
            isPlaying: Boolean,
        ): RemoteViews = RemoteViews(context.packageName, R.layout.widget_sona_playback).apply {
            setTextViewText(R.id.widget_title, title)
            setTextViewText(R.id.widget_artist, artist)
            setImageViewResource(
                R.id.widget_play_pause,
                if (isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play,
            )

            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openAppPendingIntent = PendingIntent.getActivity(
                context,
                0,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            setOnClickPendingIntent(R.id.widget_root, openAppPendingIntent)
            setOnClickPendingIntent(
                R.id.widget_prev,
                servicePendingIntent(context, 1, ACTION_WIDGET_PREVIOUS),
            )
            setOnClickPendingIntent(
                R.id.widget_play_pause,
                servicePendingIntent(context, 2, ACTION_WIDGET_PLAY_PAUSE),
            )
            setOnClickPendingIntent(
                R.id.widget_next,
                servicePendingIntent(context, 3, ACTION_WIDGET_NEXT),
            )
        }

        private fun servicePendingIntent(
            context: Context,
            requestCode: Int,
            action: String,
        ): PendingIntent {
            val intent = Intent(context, SonaPlaybackService::class.java).apply {
                this.action = action
            }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                PendingIntent.getForegroundService(context, requestCode, intent, flags)
            } else {
                PendingIntent.getService(context, requestCode, intent, flags)
            }
        }
    }
}
