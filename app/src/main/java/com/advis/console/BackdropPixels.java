package com.advis.console;

/** Separable, edge-clamped blur for the small in-app dock buffer on older hardware. */
final class BackdropPixels {
    private BackdropPixels() {}

    static void blur(int[] pixels, int[] scratch, int width, int height, int radius) {
        if (width <= 0 || height <= 0 || radius <= 0) return;
        pass(pixels, scratch, width, height, radius, true);
        pass(scratch, pixels, width, height, radius, false);
    }

    private static void pass(int[] input, int[] output, int w, int h, int r, boolean horizontal) {
        int length = horizontal ? w : h, lines = horizontal ? h : w;
        int step = horizontal ? 1 : w, across = horizontal ? w : 1;
        int count = r * 2 + 1;
        for (int line = 0; line < lines; line++) {
            int base = line * across, red=0,green=0,blue=0;
            for(int d=-r;d<=r;d++) {
                int pixel=input[base+clamp(d,length)*step];
                red+=(pixel>>16)&255; green+=(pixel>>8)&255; blue+=pixel&255;
            }
            for(int k=0;k<length;k++) {
                output[base+k*step]=0xff000000 | (red/count)<<16 | (green/count)<<8 | blue/count;
                int out=input[base+clamp(k-r,length)*step], in=input[base+clamp(k+r+1,length)*step];
                red+=((in>>16)&255)-((out>>16)&255);
                green+=((in>>8)&255)-((out>>8)&255);
                blue+=(in&255)-(out&255);
            }
        }
    }

    private static int clamp(int i,int size) { return Math.max(0,Math.min(size-1,i)); }
}
