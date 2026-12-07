package com.pmdeveloper.qbill;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.View;

/**
 * Matcha-Mint & Tangerine Bistro Aurora 3D Sphere & Pastel Orb Backdrop View.
 */
public final class BillCanvasViews {
    private BillCanvasViews() {}

    public static class AuroraBistroBackdropView extends View {
        private final boolean lightMode;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int lastW = -1, lastH = -1;
        private Shader bgShader;
        private Shader[] orbShaders;
        private float[] orbCx, orbCy, orbR;
        private Shader[] sphereShaders;
        private Shader[] haloShaders;
        private float[] spCx, spCy, spR;

        public AuroraBistroBackdropView(Context ctx, boolean light) {
            super(ctx);
            this.lightMode = light;
        }

        private void prepare(int w, int h) {
            if (w <= 0 || h <= 0) return;
            lastW = w;
            lastH = h;
            bgShader = lightMode
                    ? new LinearGradient(0f, 0f, w, h,
                            new int[]{ Color.parseColor("#E9FCF4"), Color.parseColor("#F4FAF8"), Color.parseColor("#FFF4EB") },
                            new float[]{ 0f, 0.5f, 1f }, Shader.TileMode.CLAMP)
                    : null;
            orbCx = new float[]{ w * 0.16f, w * 0.86f, w * 0.24f, w * 0.78f };
            orbCy = new float[]{ h * 0.14f, h * 0.34f, h * 0.68f, h * 0.86f };
            orbR  = new float[]{ w * 0.82f, w * 0.76f, w * 0.74f, w * 0.80f };
            int[] cols = lightMode
                    ? new int[]{
                            Color.argb(135, 16, 185, 129),   // Matcha Emerald
                            Color.argb(120, 249, 115, 22),   // Warm Tangerine
                            Color.argb(125, 20, 184, 166),   // Soft Aqua-Teal
                            Color.argb(110, 245, 158, 11)    // Lemon-Gold
                    }
                    : new int[]{
                            Color.argb(135, 5, 150, 105),
                            Color.argb(105, 234, 88, 12),
                            Color.argb(95, 13, 148, 136),
                            Color.argb(80, 217, 119, 6)
                    };
            orbShaders = new Shader[4];
            for (int i = 0; i < 4; i++) {
                orbShaders[i] = new RadialGradient(orbCx[i], orbCy[i], orbR[i],
                        new int[]{ cols[i], Color.argb(0, Color.red(cols[i]), Color.green(cols[i]), Color.blue(cols[i])) },
                        new float[]{ 0f, 1f }, Shader.TileMode.CLAMP);
            }

            spCx = new float[]{ w * 0.82f, w * 0.15f, w * 0.74f, w * 0.24f };
            spCy = new float[]{ h * 0.21f, h * 0.44f, h * 0.68f, h * 0.86f };
            spR  = new float[]{ w * 0.20f, w * 0.15f, w * 0.21f, w * 0.14f };
            sphereShaders = new Shader[4];
            haloShaders = new Shader[4];
            int[] tintRgb = new int[]{
                    Color.rgb(16, 185, 129),
                    Color.rgb(249, 115, 22),
                    Color.rgb(20, 184, 166),
                    Color.rgb(245, 158, 11)
            };
            for (int i = 0; i < 4; i++) {
                float r = spR[i];
                int c = tintRgb[i];
                haloShaders[i] = new RadialGradient(spCx[i], spCy[i], r * 1.45f,
                        new int[]{ Color.argb(lightMode ? 60 : 50, Color.red(c), Color.green(c), Color.blue(c)),
                                Color.argb(0, Color.red(c), Color.green(c), Color.blue(c)) },
                        new float[]{ 0f, 1f }, Shader.TileMode.CLAMP);

                int hi = lightMode ? Color.argb(180, 255, 255, 255) : Color.argb(105, 225, 252, 240);
                int mid = lightMode ? Color.argb(85, Color.red(c), Color.green(c), Color.blue(c))
                        : Color.argb(72, Color.red(c), Color.green(c), Color.blue(c));
                int rim = lightMode ? Color.argb(24, 255, 255, 255) : Color.argb(20, 52, 211, 153);
                sphereShaders[i] = new RadialGradient(
                        spCx[i] - r * 0.36f, spCy[i] - r * 0.36f, r * 1.25f,
                        new int[]{ hi, mid, rim },
                        new float[]{ 0f, 0.56f, 1f }, Shader.TileMode.CLAMP);
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            int w = getWidth(), h = getHeight();
            if (w != lastW || h != lastH || orbShaders == null) prepare(w, h);
            if (bgShader != null) {
                paint.setShader(bgShader);
                canvas.drawRect(0f, 0f, w, h, paint);
            } else {
                canvas.drawColor(BillTheme.bg(lightMode));
            }
            if (orbShaders != null) {
                for (int i = 0; i < orbShaders.length; i++) {
                    paint.setShader(orbShaders[i]);
                    canvas.drawCircle(orbCx[i], orbCy[i], orbR[i], paint);
                }
            }
            if (haloShaders != null) {
                for (int i = 0; i < haloShaders.length; i++) {
                    paint.setShader(haloShaders[i]);
                    canvas.drawCircle(spCx[i], spCy[i], spR[i] * 1.45f, paint);
                }
            }
            if (sphereShaders != null) {
                for (int i = 0; i < sphereShaders.length; i++) {
                    paint.setShader(sphereShaders[i]);
                    canvas.drawCircle(spCx[i], spCy[i], spR[i], paint);
                }
            }
            paint.setShader(null);
        }
    }
}
