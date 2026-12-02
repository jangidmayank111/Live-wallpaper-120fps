package com.live.wallpaper

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import android.service.wallpaper.WallpaperService
import android.view.Choreographer
import android.view.MotionEvent
import android.view.Surface
import android.view.SurfaceHolder
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sin

class LiveWallpaperService : WallpaperService() {

    override fun onCreateEngine(): Engine = LiveEngine()

    inner class LiveEngine : Engine() {

        private val choreographer = Choreographer.getInstance()
        private var isRunning = false
        private var startTimeNanos = System.nanoTime()
        private var lastFrameNanos = startTimeNanos

        private var width = 0
        private var height = 0

        // Smooth homescreen swipe parallax
        private var targetScroll = 0.5f
        private var currentScroll = 0.5f

        // Interactive touch ripple state
        private var touchX = 0f
        private var touchY = 0f
        private var touchStrength = 0f

        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // Multi-layer Domain-Warped Liquid Silk + Touch Ripples (Android 13+ GPU)
        private val agslCode = """
            uniform float2 uResolution;
            uniform float uTime;
            uniform float uScroll;
            uniform float2 uTouch;
            uniform float uTouchStrength;

            float2 warp(float2 p, float t) {
                float2 q = float2(
                    sin(p.x * 1.4 + t * 0.7 + cos(p.y * 1.7 - t * 0.5)),
                    cos(p.y * 1.5 - t * 0.6 + sin(p.x * 1.6 + t * 0.8))
                );
                return p + 0.45 * q;
            }

            half4 main(float2 fragCoord) {
                float2 uv = (fragCoord - 0.5 * uResolution) / min(uResolution.x, uResolution.y);
                uv.x += (uScroll - 0.5) * 0.6;

                if (uTouchStrength > 0.001) {
                    float2 tPos = (uTouch - 0.5 * uResolution) / min(uResolution.x, uResolution.y);
                    tPos.x += (uScroll - 0.5) * 0.6;
                    float2 diff = uv - tPos;
                    float dist = length(diff) + 0.0001;
                    float ripple = sin(dist * 18.0 - uTime * 8.0) * exp(-dist * 3.5);
                    uv += normalize(diff) * ripple * 0.12 * uTouchStrength;
                }

                float2 p = uv * 1.6;
                float t = uTime * 0.55;
                p = warp(p, t);
                p = warp(p * 1.15, t * 1.1 + 1.7);
                p = warp(p * 1.1, t * 0.9 + 3.1);

                float f = 0.5 + 0.5 * sin(p.x * 2.2 + cos(p.y * 2.0 + t));
                float f2 = 0.5 + 0.5 * cos(p.y * 2.5 - sin(p.x * 1.8 - t * 0.8));
                float ridge = pow(clamp(1.0 - abs(sin(p.x * 2.0 + p.y * 1.5)), 0.0, 1.0), 3.0);

                float3 c0 = float3(0.02, 0.03, 0.08);
                float3 c1 = float3(0.04, 0.62, 0.88);
                float3 c2 = float3(0.58, 0.12, 0.82);
                float3 c3 = float3(0.95, 0.35, 0.55);

                float3 col = mix(c0, c1, smoothstep(0.15, 0.85, f));
                col = mix(col, c2, smoothstep(0.25, 0.9, f2) * 0.75);
                col += c3 * ridge * 0.45;

                if (uTouchStrength > 0.001) {
                    float2 tPos = (uTouch - 0.5 * uResolution) / min(uResolution.x, uResolution.y);
                    tPos.x += (uScroll - 0.5) * 0.6;
                    float d = length(uv - tPos);
                    col += float3(0.35, 0.85, 1.0) * exp(-d * 4.5) * uTouchStrength * 0.75;
                }

                return half4(half3(clamp(col, 0.0, 1.0)), 1.0);
            }
        """.trimIndent()

        private val runtimeShader: RuntimeShader? =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                RuntimeShader(agslCode)
            } else null

        private val frameCallback = object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                if (!isRunning) return
                drawFrame(frameTimeNanos)
                choreographer.postFrameCallback(this)
            }
        }

        override fun onCreate(surfaceHolder: SurfaceHolder) {
            super.onCreate(surfaceHolder)
            setTouchEventsEnabled(true)
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, w: Int, h: Int) {
            super.onSurfaceChanged(holder, format, w, h)
            width = w
            height = h
            request120Hz(holder)
        }

        private fun request120Hz(holder: SurfaceHolder) {
            if (!holder.surface.isValid) return
            if (Build.VERSION.
