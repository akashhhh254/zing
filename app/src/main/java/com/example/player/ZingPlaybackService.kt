package com.example.player

import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.TransferListener
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.example.MainActivity
import com.example.R
import com.example.data.remote.BackendClientFactory

@OptIn(UnstableApi::class)
class ZingPlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val okHttpClient = BackendClientFactory.createAuthorizedOkHttpClient()
        val httpFactory = OkHttpDataSource.Factory(okHttpClient)
        val defaultFactory = DefaultDataSource.Factory(this, httpFactory)

        val routingFactory = DataSource.Factory {
            val base = defaultFactory.createDataSource()
            object : DataSource {
                private var currentSpec: DataSpec? = null
                private var currentPosition: Long = 0L
                private var logicalEnd: Long = C.LENGTH_UNSET.toLong()

                override fun addTransferListener(transferListener: TransferListener) {
                    base.addTransferListener(transferListener)
                }

                override fun open(dataSpec: DataSpec): Long {
                    val scheme = dataSpec.uri.scheme?.lowercase()
                    val isHttp = scheme == "http" || scheme == "https"
                    currentSpec = dataSpec
                    currentPosition = dataSpec.position
                    logicalEnd = C.LENGTH_UNSET.toLong()

                    val openedLength = base.open(dataSpec)
                    if (isHttp) {
                        val totalFromRange = BackendClientFactory.parseContentRangeTotal(base.responseHeaders)
                        if (totalFromRange != null && totalFromRange > dataSpec.position) {
                            val endPos = if (dataSpec.length != C.LENGTH_UNSET.toLong()) {
                                minOf(totalFromRange, dataSpec.position + dataSpec.length)
                            } else {
                                totalFromRange
                            }
                            logicalEnd = endPos
                            return endPos - dataSpec.position
                        }
                    }
                    logicalEnd = if (openedLength != C.LENGTH_UNSET.toLong()) {
                        dataSpec.position + openedLength
                    } else {
                        C.LENGTH_UNSET.toLong()
                    }
                    return openedLength
                }

                override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
                    if (length == 0) return 0
                    while (true) {
                        if (logicalEnd != C.LENGTH_UNSET.toLong() && currentPosition >= logicalEnd) {
                            return C.RESULT_END_OF_INPUT
                        }
                        val toRead = if (logicalEnd != C.LENGTH_UNSET.toLong()) {
                            minOf(length.toLong(), logicalEnd - currentPosition).toInt()
                        } else {
                            length
                        }
                        val bytesRead = base.read(buffer, offset, toRead)
                        if (bytesRead != C.RESULT_END_OF_INPUT) {
                            currentPosition += bytesRead
                            return bytesRead
                        }
                        if (logicalEnd != C.LENGTH_UNSET.toLong() && currentPosition < logicalEnd) {
                            val spec = currentSpec ?: return C.RESULT_END_OF_INPUT
                            try {
                                base.close()
                            } catch (_: Exception) {
                            }
                            val nextLength = if (spec.length != C.LENGTH_UNSET.toLong()) {
                                logicalEnd - currentPosition
                            } else {
                                C.LENGTH_UNSET.toLong()
                            }
                            val nextSpec = spec.buildUpon()
                                .setPosition(currentPosition)
                                .setLength(nextLength)
                                .build()
                            val nextOpened = base.open(nextSpec)
                            if (nextOpened == 0L) {
                                return C.RESULT_END_OF_INPUT
                            }
                            continue
                        }
                        return C.RESULT_END_OF_INPUT
                    }
                }

                override fun getUri(): Uri? = base.uri

                override fun getResponseHeaders(): Map<String, List<String>> = base.responseHeaders

                override fun close() {
                    currentSpec = null
                    currentPosition = 0L
                    logicalEnd = C.LENGTH_UNSET.toLong()
                    base.close()
                }
            }
        }

        val mediaSourceFactory = DefaultMediaSourceFactory(routingFactory)
            .setLoadErrorHandlingPolicy(DefaultLoadErrorHandlingPolicy(5))

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(mediaSourceFactory)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()

        val notificationProvider = DefaultMediaNotificationProvider.Builder(this)
            .build()
            .apply {
                setSmallIcon(R.drawable.ic_zing_mark)
            }
        setMediaNotificationProvider(notificationProvider)

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val sessionActivityPendingIntent = PendingIntent.getActivity(
            this,
            1001,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivityPendingIntent)
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0 || player.playbackState == Player.STATE_ENDED) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        super.onDestroy()
    }
}
