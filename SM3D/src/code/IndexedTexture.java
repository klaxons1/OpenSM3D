package code;

import java.io.DataInputStream;
import java.io.IOException;

/** The game's indexed texture format: two size bytes, indices, and RGB palette. */
final class IndexedTexture {
    final int width;
    final int height;
    final byte[] pixels;
    final byte[] palette;
    final boolean opaque;

    IndexedTexture(DataInputStream data, DataInputStream colors) throws IOException {
        width = data.readUnsignedByte() + 1;
        height = data.readUnsignedByte() + 1;
        pixels = new byte[width * height];
        data.readFully(pixels);
        byte[] rgb = new byte[256 * 3];
        colors.readFully(rgb);
        boolean transparent = false;
        // Only palette entry zero can be transparent in this file format.
        if(rgb[0] == 0 && (rgb[1] & 255) == 255 && rgb[2] == 0) {
            for(int i = 0; i < pixels.length; i++) {
                if(pixels[i] == 0) {
                    transparent = true;
                    break;
                }
            }
        }
        opaque = !transparent;
        if(opaque) {
            palette = rgb;
        } else {
            palette = new byte[256 * 4];
            for(int i = 0; i < 256; i++) {
                System.arraycopy(rgb, i * 3, palette, i * 4, 3);
                palette[i * 4 + 3] = (byte) (i == 0 ? 0 : 255);
            }
        }
    }
}
