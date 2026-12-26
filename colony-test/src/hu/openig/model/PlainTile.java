package hu.openig.model;

import java.awt.image.BufferedImage;

/** A tile without the old screen buffers, which need a real AWT screen. In this package because createImage is package-private. */
public class PlainTile extends Tile {
    public PlainTile(int width, int height, BufferedImage image) {
        super(width, height, image, null);
    }
    @Override
    BufferedImage createImage(int w, int h) {
        return new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
    }
}
