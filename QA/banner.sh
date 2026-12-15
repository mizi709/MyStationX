#!/bin/bash
set -eu
# Generate the TV launcher asset at 320 x 180 from brand geometry.
convert -size 960x540 xc:'#0d0d15' -fill '#ffb552' -draw 'roundrectangle 87,255 105,291 9,9' -fill '#ff974c' -draw 'roundrectangle 114,219 132,321 9,9' -fill '#ff7753' -draw 'roundrectangle 141,184 159,356 9,9' -fill '#ff5f57' -draw 'roundrectangle 168,213 186,327 9,9' -fill '#ff3d64' -draw 'roundrectangle 195,243 213,297 9,9' -font /usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf -pointsize 92 -fill white -draw "text 248,299 'MyStationX'" -resize 320x180 PNG24:app/src/main/res/drawable-nodpi/banner.png
