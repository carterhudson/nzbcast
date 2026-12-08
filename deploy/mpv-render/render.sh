#!/bin/bash
# Renders the on-screen controls to PNGs without a screen. Run on the box: deploy/mpv-render/render.sh <work dir>
# mpv's image output skips its overlay, so the overlay's ASS is dumped and burned onto a frame with ffmpeg.
set -euo pipefail
work=$1
here=$(cd "$(dirname "$0")" && pwd)
cd "$work"
[ -f clip.mkv ] || {
    ffmpeg -loglevel error -f lavfi -i testsrc2=size=1920x1080:rate=24 -f lavfi -i sine=440 -f lavfi -i sine=660 \
        -t 120 -map 0 -map 1 -map 2 -c:v libx264 -preset ultrafast -c:a aac -ac:a:0 6 \
        -metadata:s:a:0 language=eng -metadata:s:a:1 language=jpn -y clip0.mkv
    printf '1\n00:00:00,000 --> 00:02:00,000\nHello\n' > s.srt
    ffmpeg -loglevel error -i clip0.mkv -i s.srt -i s.srt -map 0 -map 1 -map 2 -c copy -c:s srt \
        -metadata:s:s:0 language=eng -metadata:s:s:1 language=spa -disposition:s:1 0 -y clip.mkv
}
rm -rf ass shots && mkdir ass shots
mpv --config-dir="$here/../mpv" --vo=null --ao=null --pause=no --start=60 --force-media-title="Frieren · S01E04" \
    --script-opts=slothstream_osd-next=yes --script="$here/drive.lua" --script-opts-append=render-out="$work/ass" \
    clip.mkv > /dev/null 2>&1 || true
ffmpeg -loglevel error -ss 10 -i clip.mkv -frames:v 1 -y frame.png
for dump in ass/*.ass; do
    name=$(basename "$dump" .ass)
    {
        printf '[Script Info]\nScriptType: v4.00+\nPlayResX: 1920\nPlayResY: 1080\n\n[V4+ Styles]\n'
        printf 'Format: Name, Fontname, Fontsize, PrimaryColour\nStyle: Default,Atkinson Hyperlegible,32,&H00FFFFFF\n\n'
        printf '[Events]\nFormat: Layer, Start, End, Style, Text\n'
        sed 's/^/Dialogue: 0,0:00:00.00,0:00:10.00,Default,/' "$dump"
    } > "$dump.full"
    ffmpeg -loglevel error -i frame.png -vf "ass=$dump.full:fontsdir=$here/../mpv/fonts" -y "shots/$name.png"
done
ls shots
