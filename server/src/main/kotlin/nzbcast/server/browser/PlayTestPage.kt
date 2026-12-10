package nzbcast.server.browser

/**
 * Phase 1 of browser playback: a bare page that plays one title through /play/{id} and shows how long it took. It
 * asks the browser which codecs it decodes, so the server picks direct play, a remux or a transcode for this browser.
 * The JavaScript uses no template literals, since a `$` would start a Kotlin template here.
 */
internal val PLAY_TEST_PAGE = """
<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>NzbCast browser playback test</title>
<style>
:root{color-scheme:dark}
body{margin:0;background:#0d1c24;color:#e6eef0;font:16px/1.5 system-ui,sans-serif}
main{max-width:1100px;margin:0 auto;padding:16px}
form{display:flex;flex-wrap:wrap;gap:8px 12px;align-items:end;margin-bottom:12px}
label{display:grid;font-size:13px;gap:2px}
input,select,button{font:inherit;font-size:16px;padding:6px 10px;border-radius:6px;border:1px solid #3a5866;background:#112a34;color:inherit}
input{width:9em}
#streamId{width:22em}
button{cursor:pointer;background:#d6127e;border-color:#d6127e;color:#fff}
video{width:100%;background:#000;aspect-ratio:16/9;display:block}
.bar{display:flex;gap:10px;align-items:center;margin-top:8px}
#seek{flex:1}
#clock{font-variant-numeric:tabular-nums;white-space:nowrap}
pre{background:#112a34;padding:10px;border-radius:6px;font-size:13px;white-space:pre-wrap;min-height:6em}
</style>
</head>
<body>
<main>
<h1>Browser playback test</h1>
<form id="byTitle">
  <label>Type<select id="type"><option value="movie">Movie</option><option value="episode">Episode</option></select></label>
  <label>TMDB id<input id="tmdbId" inputmode="numeric" required></label>
  <label>Season<input id="season" inputmode="numeric" value="1"></label>
  <label>Episode<input id="episode" inputmode="numeric" value="1"></label>
  <button>Find and play</button>
</form>
<form id="byStream">
  <label>Or a stream id from an earlier run<input id="streamId"></label>
  <button>Play stream</button>
</form>
<video id="video" playsinline></video>
<div class="bar">
  <button id="toggle" type="button">Pause</button>
  <input id="seek" type="range" min="0" max="0" step="1" value="0" aria-label="Position">
  <span id="clock">0:00 / 0:00</span>
</div>
<pre id="log"></pre>
</main>
<script>
{
const video = document.getElementById('video');
const seek = document.getElementById('seek');
const clock = document.getElementById('clock');
const logBox = document.getElementById('log');
let id = null, info = null, offset = 0, requestedAt = 0, dragging = false;

const log = function (text) {
  logBox.textContent += new Date().toLocaleTimeString() + '  ' + text + '\n';
};
const clockText = function (s) {
  s = Math.max(0, Math.floor(s));
  const h = Math.floor(s / 3600), m = Math.floor(s / 60) % 60, sec = String(s % 60).padStart(2, '0');
  return (h ? h + ':' + String(m).padStart(2, '0') : m) + ':' + sec;
};

// Codec names as ffprobe reports them, each checked with a representative MSE codec string.
const probes = {
  video: { h264: 'video/mp4; codecs="avc1.640028"', hevc: 'video/mp4; codecs="hvc1.1.6.L120.90"', av1: 'video/mp4; codecs="av01.0.08M.08"', vp9: 'video/mp4; codecs="vp09.00.40.08"' },
  audio: { aac: 'audio/mp4; codecs="mp4a.40.2"', opus: 'audio/mp4; codecs="opus"', mp3: 'audio/mp4; codecs="mp4a.6B"', flac: 'audio/mp4; codecs="flac"', ac3: 'audio/mp4; codecs="ac-3"', eac3: 'audio/mp4; codecs="ec-3"' }
};
const supported = function (kind) {
  return Object.keys(probes[kind]).filter(function (name) {
    return window.MediaSource && MediaSource.isTypeSupported(probes[kind][name]);
  }).join(',');
};
const codecQuery = 'video=' + supported('video') + '&audio=' + supported('audio');
log('This browser decodes ' + codecQuery.replace('&', ', '));

const playFrom = function (start) {
  offset = info.seeksByRestart ? start : 0;
  requestedAt = performance.now();
  if (info.seeksByRestart) {
    video.src = '/play/' + encodeURIComponent(id) + '?start=' + Math.floor(start) + '&' + codecQuery;
  } else {
    if (!video.src) video.src = '/play/' + encodeURIComponent(id) + '?' + codecQuery;
    video.currentTime = start;
  }
  video.play().catch(function (e) { log('Play refused: ' + e.message); });
};

const playStream = async function (streamId) {
  id = streamId;
  document.getElementById('streamId').value = id;
  const started = performance.now();
  const response = await fetch('/play/' + encodeURIComponent(id) + '/info?' + codecQuery);
  if (!response.ok) { log('Info failed: ' + response.status + ' ' + await response.text()); return; }
  info = await response.json();
  log('Probed in ' + Math.round(performance.now() - started) + ' ms: ' + clockText(info.durationSeconds) +
    (info.seeksByRestart ? ', through ffmpeg (seeking restarts it)' : ', direct play'));
  seek.max = Math.floor(info.durationSeconds);
  video.removeAttribute('src');
  playFrom(0);
};

document.getElementById('byTitle').addEventListener('submit', async function (event) {
  event.preventDefault();
  const tmdbId = Number(document.getElementById('tmdbId').value);
  const target = document.getElementById('type').value === 'movie'
    ? { type: 'movie', tmdbId: tmdbId }
    : { type: 'episode', tmdbId: tmdbId, season: Number(document.getElementById('season').value), episode: Number(document.getElementById('episode').value) };
  log('Finding a release that plays...');
  const started = performance.now();
  const response = await fetch('/play', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ target: target }) });
  const result = await response.json();
  if (result.type !== 'started') { log('No release played: ' + (result.reason || response.status)); return; }
  log('Release ready in ' + Math.round(performance.now() - started) + ' ms: ' + (result.source && result.source.releaseName || 'unnamed'));
  await playStream(result.streamUrl.split('/').pop());
});
document.getElementById('byStream').addEventListener('submit', function (event) {
  event.preventDefault();
  const value = document.getElementById('streamId').value.trim();
  if (value) playStream(value);
});

video.addEventListener('playing', function () {
  if (requestedAt) log('Playing after ' + Math.round(performance.now() - requestedAt) + ' ms from ' + clockText(offset + video.currentTime));
  requestedAt = 0;
});
video.addEventListener('error', function () { log('Video error: ' + (video.error && video.error.message || 'unknown')); });
video.addEventListener('timeupdate', function () {
  if (!info) return;
  const now = offset + video.currentTime;
  if (!dragging) seek.value = Math.floor(now);
  clock.textContent = clockText(now) + ' / ' + clockText(info.durationSeconds);
});
seek.addEventListener('input', function () { dragging = true; clock.textContent = clockText(seek.value) + ' / ' + clockText(info ? info.durationSeconds : 0); });
seek.addEventListener('change', function () { dragging = false; if (info) playFrom(Number(seek.value)); });
document.getElementById('toggle').addEventListener('click', function (event) {
  if (video.paused) { video.play(); event.target.textContent = 'Pause'; } else { video.pause(); event.target.textContent = 'Play'; }
});
}
</script>
</body>
</html>
"""
