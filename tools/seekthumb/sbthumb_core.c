/* Copied from Stremio Origin (tools/thumb/sbthumb.c) for Nuvio's seek-bar pictures; the JNI wrapper is sbthumb_jni.c.
   libsbthumb: one small picture of the keyframe at a time, for the seek bar. Matroska / MP4 read through the app's range
   reader (no network code in here), H.264 / HEVC / AV1 (dav1d) / VP9 / VP8 / MPEG-4 / MPEG-2 / VC-1 decoded in software on the thumbnail thread, scaled down, HDR10 (PQ)
   tone-mapped to SDR with a lookup table. Built by tools/thumb/build.sh against a minimal FFmpeg (LGPL 2.1+). */
#include <libavformat/avformat.h>
#include <libavcodec/avcodec.h>
#include <libswscale/swscale.h>
#include <libavutil/mem.h>
#include <libavutil/pixdesc.h>
#include <libavutil/dovi_meta.h>
#include <libavutil/ffversion.h>
#include <math.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include "sbthumb.h"

#define IOBUF (64 * 1024)
#define MAXPKTS 80
struct SbtSrc {
  sbt_read rd; void *ud; long long size, pos; volatile int *stop, abortRead; long long readCnt, budget;
  AVFormatContext *ic; AVIOContext *io; AVCodecContext *dec; int vi; AVFrame *fr; AVPacket *pk; struct SwsContext *sws;
  unsigned char lut[256]; int hdr;
};
static void say(char *err, int n, const char *what, int code) { char e[96] = ""; if (code) av_strerror(code, e, sizeof e); snprintf(err, n, "%s%s%s", what, code ? ": " : "", e); }

static int io_read(void *o, uint8_t *buf, int n) {
  SbtSrc *s = o; if ((s->stop && *s->stop) || (s->budget && s->readCnt > s->budget)) return AVERROR_EXIT;
  int r = s->rd(s->ud, s->pos, buf, n);
  if (r > 0) { s->pos += r; s->readCnt += r; return r; }
  return r == 0 ? AVERROR_EOF : (s->stop && *s->stop) ? AVERROR_EXIT : AVERROR(EIO);
}
static int64_t io_seek(void *o, int64_t off, int whence) {
  SbtSrc *s = o; whence &= ~AVSEEK_FORCE;
  if (whence == AVSEEK_SIZE) return s->size > 0 ? s->size : AVERROR(ENOSYS);
  int64_t p = whence == SEEK_SET ? off : whence == SEEK_CUR ? s->pos + off : whence == SEEK_END && s->size > 0 ? s->size + off : -1;
  if (p < 0) return AVERROR(EINVAL); s->pos = p; return p;
}
static int interrupted(void *o) { SbtSrc *s = o; return (s->stop && *s->stop) || (s->budget && s->readCnt > s->budget); }

/* PQ (SMPTE ST 2084) encoded value -> SDR: the PQ curve to light, 203 nits as white, a soft shoulder for what is
   brighter (extended Reinhard, 800 nits to white), then the sRGB curve. One table for the three colour channels. */
static void pq_lut(unsigned char *lut) {
  const double m1 = 2610.0 / 16384, m2 = 2523.0 / 4096 * 128, c1 = 3424.0 / 4096, c2 = 2413.0 / 4096 * 32, c3 = 2392.0 / 4096 * 32;
  for (int i = 0; i < 256; i++) {
    double e = i / 255.0, p = pow(e, 1 / m2), nits = 10000.0 * pow(fmax(p - c1, 0) / (c2 - c3 * p), 1 / m1), l = nits / 203.0, lw = 4.0;
    double d = l * (1 + l / (lw * lw)) / (1 + l); if (d > 1) d = 1;
    double v = d <= 0.0031308 ? 12.92 * d : 1.055 * pow(d, 1 / 2.4) - 0.055; lut[i] = (unsigned char)(v * 255 + 0.5);
  }
}
static void src_free(SbtSrc *s) {
  if (s->sws) sws_freeContext(s->sws); av_frame_free(&s->fr); av_packet_free(&s->pk); avcodec_free_context(&s->dec);
  if (s->ic) avformat_close_input(&s->ic); if (s->io) { av_freep(&s->io->buffer); avio_context_free(&s->io); } free(s);
}
static SbtSrc *sbt_open(sbt_read rd, void *ud, long long size, volatile int *stop, int threads, char *err, int errn) {
  SbtSrc *s = calloc(1, sizeof *s); if (!s) { snprintf(err, errn, "out of memory"); return NULL; }
  s->rd = rd; s->ud = ud; s->size = size; s->stop = stop; s->vi = -1; av_log_set_level(getenv("SB_THUMB_AVLOG") ? AV_LOG_WARNING : AV_LOG_FATAL);
  s->budget = 24LL << 20; /* a look at the head and the index is far below this; a get re-arms it */
  int r; unsigned char *b = av_malloc(IOBUF); s->io = b ? avio_alloc_context(b, IOBUF, 0, s, io_read, NULL, io_seek) : NULL; s->ic = avformat_alloc_context();
  if (!s->io || !s->ic) { av_free(b); snprintf(err, errn, "out of memory"); goto fail; }
  s->ic->pb = s->io; s->ic->flags |= AVFMT_FLAG_CUSTOM_IO; s->ic->interrupt_callback.callback = interrupted; s->ic->interrupt_callback.opaque = s;
  if ((r = avformat_open_input(&s->ic, NULL, NULL, NULL)) < 0) { say(err, errn, "not a file this reads", r); goto fail; }
  const char *other = NULL; for (unsigned i = 0; i < s->ic->nb_streams; i++) { AVCodecParameters *p = s->ic->streams[i]->codecpar;
    if (p->codec_type == AVMEDIA_TYPE_VIDEO && s->vi < 0 && !(s->ic->streams[i]->disposition & AV_DISPOSITION_ATTACHED_PIC)) { if (avcodec_find_decoder(p->codec_id)) s->vi = (int)i; else if (!other) other = avcodec_get_name(p->codec_id); } /* the first picture there is a decoder for (a cover is not one) */
    if (s->vi != (int)i) s->ic->streams[i]->discard = AVDISCARD_ALL; }
  if (s->vi < 0) { snprintf(err, errn, "no picture this decodes (%s)", other ? other : "none in the file"); goto fail; }
  AVStream *V = s->ic->streams[s->vi]; AVCodecParameters *cp = V->codecpar;
  { const AVPacketSideData *sd = av_packet_side_data_get(cp->coded_side_data, cp->nb_coded_side_data, AV_PKT_DATA_DOVI_CONF); /* profile 5's colours only make sense to a Dolby Vision decoder */
    if (sd && sd->size >= sizeof(AVDOVIDecoderConfigurationRecord) && ((const AVDOVIDecoderConfigurationRecord *)sd->data)->dv_profile == 5) { snprintf(err, errn, "Dolby Vision profile 5"); goto fail; } }
  const AVCodec *c = avcodec_find_decoder(cp->codec_id); s->dec = c ? avcodec_alloc_context3(c) : NULL; if (!s->dec) { snprintf(err, errn, "no decoder"); goto fail; }
  avcodec_parameters_to_context(s->dec, cp); s->dec->thread_count = threads > 0 ? threads : 1; s->dec->thread_type = threads > 1 ? FF_THREAD_SLICE | FF_THREAD_FRAME : 0;
  s->dec->skip_frame = AVDISCARD_NONKEY; s->dec->skip_loop_filter = AVDISCARD_ALL; s->dec->flags2 |= AV_CODEC_FLAG2_FAST; s->dec->flags |= AV_CODEC_FLAG_LOW_DELAY; /* keyframes only, no deblocking: about a quarter faster, a touch softer */
  if ((r = avcodec_open2(s->dec, c, NULL)) < 0) { say(err, errn, "decoder", r); goto fail; }
  s->fr = av_frame_alloc(); s->pk = av_packet_alloc(); if (!s->fr || !s->pk) { snprintf(err, errn, "out of memory"); goto fail; }
  s->hdr = cp->color_trc == AVCOL_TRC_SMPTE2084; if (s->hdr) pq_lut(s->lut);
  return s;
fail: src_free(s); return NULL;
}
static int sbt_get(SbtSrc *s, double t, int w, unsigned char *rgba, int cap, int *ow, int *oh, double *key, char *err, int errn) {
  AVStream *V = s->ic->streams[s->vi]; int r; s->budget = s->readCnt + (24LL << 20);
  if (t < 0) t = 0; int64_t ts = (int64_t)(t / av_q2d(V->time_base)) + (V->start_time != AV_NOPTS_VALUE ? V->start_time : 0);
  if ((r = av_seek_frame(s->ic, s->vi, ts, AVSEEK_FLAG_BACKWARD)) < 0) { say(err, errn, "no index to seek by", r); return -1; }
  avcodec_flush_buffers(s->dec); int got = 0;
  for (int n = 0; !got && n < MAXPKTS; n++) {
    if ((r = av_read_frame(s->ic, s->pk)) < 0) { say(err, errn, "read", r); return -1; }
    if (s->pk->stream_index != s->vi) { av_packet_unref(s->pk); continue; }
    avcodec_send_packet(s->dec, s->pk); av_packet_unref(s->pk);
    r = avcodec_receive_frame(s->dec, s->fr);
    if (r == AVERROR(EAGAIN)) { avcodec_send_packet(s->dec, NULL); r = avcodec_receive_frame(s->dec, s->fr); } /* frame threads hold the first picture back: ask for it out */
    if (r == 0) got = 1; else if (r != AVERROR(EAGAIN) && r != AVERROR_EOF) { say(err, errn, "decode", r); return -1; } else if (r == AVERROR_EOF) { avcodec_flush_buffers(s->dec); }
  }
  if (!got) { snprintf(err, errn, "no keyframe found"); return -1; }
  int fw = s->fr->width, fh = s->fr->height, h = (int)((double)w * fh / fw) & ~1; if (h < 2) h = 2; if (cap < w * h * 4) { snprintf(err, errn, "buffer too small"); av_frame_unref(s->fr); return -1; }
  s->sws = sws_getCachedContext(s->sws, fw, fh, s->fr->format, w, h, AV_PIX_FMT_RGBA, SWS_BILINEAR, NULL, NULL, NULL);
  if (!s->sws) { snprintf(err, errn, "no scaler"); av_frame_unref(s->fr); return -1; }
  { int wide = s->fr->colorspace == AVCOL_SPC_BT2020_NCL || s->fr->colorspace == AVCOL_SPC_BT2020_CL, cs = wide ? SWS_CS_BT2020 : fh >= 720 || s->fr->colorspace == AVCOL_SPC_BT709 ? SWS_CS_ITU709 : SWS_CS_ITU601;
    sws_setColorspaceDetails(s->sws, sws_getCoefficients(cs), s->fr->color_range == AVCOL_RANGE_JPEG, sws_getCoefficients(SWS_CS_ITU709), 1, 0, 1 << 16, 1 << 16); }
  uint8_t *dp[1] = { rgba }; int dl[1] = { w * 4 }; sws_scale(s->sws, (const uint8_t *const *)s->fr->data, s->fr->linesize, 0, fh, dp, dl);
  for (int i = 0; i < w * h; i++) rgba[i * 4 + 3] = 255; /* (the scaler leaves alpha as it likes; the app blends premultiplied) */
  if (s->hdr) for (int i = 0; i < w * h; i++) { rgba[i * 4] = s->lut[rgba[i * 4]]; rgba[i * 4 + 1] = s->lut[rgba[i * 4 + 1]]; rgba[i * 4 + 2] = s->lut[rgba[i * 4 + 2]]; }
  int64_t pts = s->fr->best_effort_timestamp; *key = pts == AV_NOPTS_VALUE ? t : (pts - (V->start_time != AV_NOPTS_VALUE ? V->start_time : 0)) * av_q2d(V->time_base);
  *ow = w; *oh = h; av_frame_unref(s->fr); return 0;
}
static void sbt_close(SbtSrc *s) { if (s) src_free(s); }
static const char *sbt_version(void) { return "sbthumb 2 (FFmpeg " FFMPEG_VERSION ", dav1d " SBT_DAV1D ")"; }
