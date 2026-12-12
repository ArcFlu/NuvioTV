/* JNI wrapper around the thumbnail core: Kotlin's SeekThumbNative / SeekRangeReader are the other side. One handle is used
   from one thread at a time (the provider's worker thread), except stop(), which may come from any thread. */
#include <jni.h>
#include <android/log.h>
#include "sbthumb_core.c"

typedef struct { SbtSrc *src; JNIEnv *env; jobject reader; jmethodID mid; jbyteArray buf; int bufcap; volatile int stop; } Handle;
static char g_err[160];

static int jni_read(void *ud, long long pos, unsigned char *buf, int len) {
  Handle *h = ud; JNIEnv *env = h->env; if (len > h->bufcap) len = h->bufcap;
  jint r = (*env)->CallIntMethod(env, h->reader, h->mid, (jlong)pos, h->buf, (jint)len);
  if ((*env)->ExceptionCheck(env)) { (*env)->ExceptionClear(env); return -1; }
  if (r > 0) (*env)->GetByteArrayRegion(env, h->buf, 0, r, (jbyte *)buf);
  return r;
}

JNIEXPORT jlong JNICALL Java_com_nuvio_tv_ui_screens_player_SeekThumbNative_open(JNIEnv *env, jclass cls, jobject reader, jlong size, jint threads) {
  (void)cls; Handle *h = calloc(1, sizeof *h); if (!h) { snprintf(g_err, sizeof g_err, "out of memory"); return 0; }
  jclass rc = (*env)->GetObjectClass(env, reader); h->mid = (*env)->GetMethodID(env, rc, "read", "(J[BI)I");
  if (!h->mid) { snprintf(g_err, sizeof g_err, "no read method"); free(h); return 0; }
  h->bufcap = IOBUF; jbyteArray b = (*env)->NewByteArray(env, h->bufcap); h->buf = (jbyteArray)(*env)->NewGlobalRef(env, b); (*env)->DeleteLocalRef(env, b);
  h->reader = (*env)->NewGlobalRef(env, reader); h->env = env;
  h->src = sbt_open(jni_read, h, size, &h->stop, threads, g_err, sizeof g_err);
  if (!h->src) { (*env)->DeleteGlobalRef(env, h->reader); (*env)->DeleteGlobalRef(env, h->buf); free(h); return 0; }
  return (jlong)(intptr_t)h;
}

/* 0 ok (dims = width, height; key[0] = the keyframe's time), -1 failed (lastError) */
JNIEXPORT jint JNICALL Java_com_nuvio_tv_ui_screens_player_SeekThumbNative_get(JNIEnv *env, jclass cls, jlong handle, jdouble seconds, jint width, jbyteArray out, jintArray dims, jdoubleArray key) {
  (void)cls; Handle *h = (Handle *)(intptr_t)handle; if (!h) return -1; h->env = env; h->stop = 0;
  jsize cap = (*env)->GetArrayLength(env, out); unsigned char *rgba = malloc((size_t)cap); if (!rgba) { snprintf(g_err, sizeof g_err, "out of memory"); return -1; }
  int ow = 0, oh = 0; double k = 0; int r = sbt_get(h->src, seconds, width, rgba, (int)cap, &ow, &oh, &k, g_err, sizeof g_err);
  if (r == 0) { (*env)->SetByteArrayRegion(env, out, 0, ow * oh * 4, (const jbyte *)rgba); jint d[2] = { ow, oh }; (*env)->SetIntArrayRegion(env, dims, 0, 2, d); (*env)->SetDoubleArrayRegion(env, key, 0, 1, &k); }
  free(rgba); return r;
}
JNIEXPORT void JNICALL Java_com_nuvio_tv_ui_screens_player_SeekThumbNative_stop(JNIEnv *env, jclass cls, jlong handle) { (void)env; (void)cls; Handle *h = (Handle *)(intptr_t)handle; if (h) h->stop = 1; }
JNIEXPORT void JNICALL Java_com_nuvio_tv_ui_screens_player_SeekThumbNative_close(JNIEnv *env, jclass cls, jlong handle) {
  (void)cls; Handle *h = (Handle *)(intptr_t)handle; if (!h) return; h->env = env; sbt_close(h->src);
  (*env)->DeleteGlobalRef(env, h->reader); (*env)->DeleteGlobalRef(env, h->buf); free(h);
}
JNIEXPORT jstring JNICALL Java_com_nuvio_tv_ui_screens_player_SeekThumbNative_lastError(JNIEnv *env, jclass cls) { (void)cls; return (*env)->NewStringUTF(env, g_err); }
JNIEXPORT jstring JNICALL Java_com_nuvio_tv_ui_screens_player_SeekThumbNative_version(JNIEnv *env, jclass cls) { (void)cls; return (*env)->NewStringUTF(env, sbt_version()); }
