/* The thumbnail library's interface (libsbthumb, loaded on demand by thumbs.c the first time the viewer scrubs). A
   source is a Matroska or MP4 file with an H.264 / HEVC picture, read through the app's own range reader; get decodes
   the one keyframe at or before a time and returns it scaled down as RGBA (HDR10 tone-mapped to SDR). Calls block: they
   run on the thumbnail thread, one at a time per source. */
#ifndef SB_THUMB_H
#define SB_THUMB_H
#define SBT_API_VERSION 1
typedef struct SbtSrc SbtSrc;
typedef int (*sbt_read)(void *ud, long long pos, unsigned char *buf, int len);   /* bytes read, 0 at the end, < 0 failed */
typedef struct {
  int         (*api)(void);
  const char *(*version)(void);
  /* NULL with the reason in err; size is the file's size in bytes. *stop (may be NULL) breaks the reads off */
  SbtSrc     *(*open)(sbt_read rd, void *ud, long long size, volatile int *stop, int threads, char *err, int errn);
  /* the keyframe at or before t seconds, w pixels wide (height follows the picture), into rgba (cap bytes); 0 ok
     (*ow, *oh, *key = the keyframe's time), -1 failed (err) */
  int         (*get)(SbtSrc *s, double t, int w, unsigned char *rgba, int cap, int *ow, int *oh, double *key, char *err, int errn);
  void        (*close)(SbtSrc *s);
} sbt_api;
#endif
