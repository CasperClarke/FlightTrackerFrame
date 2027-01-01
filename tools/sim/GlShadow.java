package com.flightframe;
import java.nio.*; import android.graphics.*; import android.opengl.*; import org.robolectric.annotation.*;
/** Stands in for the graphics chip, which the simulator lacks: nothing is drawn, but a picture that is used after it was thrown away is WRONG. With -Dgl=broken the chip refuses, and the app has to draw the old way. */
@Implements(GLES20.class) public class GlShadow {
  static final boolean BROKEN = "broken".equals(System.getProperty("gl"));
  static int next = 1; static final java.util.Set<Integer> names = java.util.Collections.synchronizedSet(new java.util.HashSet<>()); static long draws, texBytes; static int most, uploads;
  static int off(Buffer b) { return b == null ? 0 : b.position() * (b instanceof ByteBuffer ? 1 : b instanceof ShortBuffer ? 2 : 4); }
  @Implementation protected static void glAttachShader(int a, int b) { }
  @Implementation protected static void glBindAttribLocation(int a, int b, String s) { }
  @Implementation protected static void glBindFramebuffer(int a, int b) { }
  @Implementation protected static void glBindTexture(int a, int b) { if (b != 0 && !names.contains(b)) System.out.println("WRONG texture " + b + " is gone"); }
  @Implementation protected static void glBlendFunc(int a, int b) { }
  @Implementation protected static void glClear(int a) { }
  @Implementation protected static void glClearColor(float r, float g, float b, float a) { }
  @Implementation protected static void glCompileShader(int a) { }
  @Implementation protected static int glCreateProgram() { return next++; }
  @Implementation protected static int glCreateShader(int a) { return next++; }
  @Implementation protected static void glDeleteTextures(int n, int[] t, int o) { for (int i = 0; i < n; i++) { if (!names.remove(t[o + i])) System.out.println("WRONG deleted twice: " + t[o + i]); } }
  @Implementation protected static void glDisable(int a) { }
  @Implementation protected static void glEnable(int a) { }
  @Implementation protected static void glDrawElements(int m, int n, int t, Buffer b) { draws++; }
  @Implementation protected static void glEnableVertexAttribArray(int a) { }
  @Implementation protected static void glFramebufferTexture2D(int a, int b, int c, int t, int l) { }
  @Implementation protected static void glGenFramebuffers(int n, int[] o, int at) { o[at] = next++; }
  @Implementation protected static void glGenTextures(int n, int[] o, int at) { o[at] = next++; names.add(o[at]); most = Math.max(most, names.size()); }
  @Implementation protected static String glGetProgramInfoLog(int a) { return "program"; }
  @Implementation protected static void glGetProgramiv(int a, int b, int[] o, int at) { o[at] = 1; }
  @Implementation protected static String glGetShaderInfoLog(int a) { return "shader"; }
  @Implementation protected static void glGetShaderiv(int a, int b, int[] o, int at) { o[at] = BROKEN ? 0 : 1; }
  @Implementation protected static int glGetError() { return 0; }
  @Implementation protected static int glGetUniformLocation(int a, String s) { return 1; }
  @Implementation protected static void glLinkProgram(int a) { }
  @Implementation protected static void glPixelStorei(int a, int b) { }
  @Implementation protected static void glShaderSource(int a, String s) { }
  @Implementation protected static void glTexParameteri(int a, int b, int c) { }
  @Implementation protected static void glTexImage2D(int t, int l, int f, int w, int h, int b, int g, int y, Buffer d) { }
  @Implementation protected static void glTexSubImage2D(int t, int l, int x, int y, int w, int h, int f, int k, Buffer d) { uploads++; texBytes += 4L * w * h; }
  @Implementation protected static void glUniform2f(int l, float x, float y) { }
  @Implementation protected static void glUniform3f(int l, float x, float y, float z) { }
  @Implementation protected static void glUniformMatrix3fv(int l, int n, boolean t, float[] f, int o) { }
  @Implementation protected static void glUseProgram(int a) { }
  @Implementation protected static void glVertexAttribPointer(int i, int s, int t, boolean n, int st, Buffer b) { }
  @Implementation protected static void glViewport(int x, int y, int w, int h) { }

  @Implements(GLUtils.class) public static class Utils {
    static void whole(Bitmap b) { if (b.isRecycled()) throw new IllegalArgumentException("bitmap is recycled"); }
    @Implementation protected static void texImage2D(int t, int l, Bitmap b, int border) { whole(b); uploads++; texBytes += 4L * b.getWidth() * b.getHeight(); }
    @Implementation protected static void texSubImage2D(int t, int l, int x, int y, Bitmap b) { whole(b); uploads++; texBytes += 4L * b.getWidth() * b.getHeight(); }
  }

  /** Android's thread for the graphics chip. It draws at once, and only while there is something to draw on. */
  @Implements(GLSurfaceView.class) public static class Surface extends org.robolectric.shadows.ShadowSurfaceView {
    @org.robolectric.annotation.RealObject GLSurfaceView me; GLSurfaceView.Renderer r; boolean asked, made, paused; int w, h; static Surface last; static int frames; static boolean async;
    @Implementation protected void setRenderer(GLSurfaceView.Renderer r) { this.r = r; last = this; Thread t = new Thread(this::work, "gl"); t.setDaemon(true); t.start(); }
    @Implementation protected void setRenderMode(int m) {}
    @Implementation protected void onPause() { paused = true; }
    @Implementation protected void onResume() { paused = false; requestRender(); }
    @Implementation protected void surfaceCreated(android.view.SurfaceHolder x) {}
    @Implementation protected void surfaceDestroyed(android.view.SurfaceHolder x) {}
    @Implementation protected void surfaceChanged(android.view.SurfaceHolder x, int f, int w, int h) {}
    boolean there() { return !paused && me.isShown() && me.getWidth() > 0; }
    @Implementation protected void requestRender() { synchronized (this) { asked = true; notifyAll(); long end = System.nanoTime() + 5_000_000_000L; while (!async && asked && there() && Thread.currentThread() != me() && System.nanoTime() < end) try { wait(100); } catch (InterruptedException e) { return; } } }
    Thread worker; Thread me() { return worker; }
    void work() { worker = Thread.currentThread();
      while (true) {
        synchronized (this) { while (!asked || !there()) try { wait(50); } catch (InterruptedException e) { return; } }
        try {
          if (!made) { made = true; w = me.getWidth(); h = me.getHeight(); r.onSurfaceCreated(null, null); r.onSurfaceChanged(null, w, h); }
          if (w != me.getWidth() || h != me.getHeight()) { w = me.getWidth(); h = me.getHeight(); r.onSurfaceChanged(null, w, h); }
          r.onDrawFrame(null); frames++;
          
        } catch (Throwable t) { System.out.println("WRONG gl thread: " + t); t.printStackTrace(System.out); if (dead++ > 3) return; }
        synchronized (this) { asked = false; notifyAll(); }
      } }
    static int dead;
  }
}
