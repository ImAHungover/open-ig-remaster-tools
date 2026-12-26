package hu.openig.model;

import hu.openig.utils.XElement;

import java.awt.image.BufferedImage;

/** A tile that knows only the size of its picture. In this package because the old game keeps these methods to itself. */
public class PlainTile extends Tile {
    /** The size in the dots of 1996. */
    public PlainTile(int width, int height, int imageWidth, int imageHeight) {
        super(width, height, new BufferedImage(imageWidth, imageHeight, BufferedImage.TYPE_BYTE_BINARY), null);
    }

    private static final BufferedImage NOTHING = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);

    @Override
    BufferedImage createImage(int w, int h) {
        return NOTHING;
    }

    /** The buildings, roads and paved ground of a planet in a saved game, like World.load. */
    public static void load(PlanetSurface surface, BuildingModel model, XElement planet) {
        surface.setBuildings(model, planet, null); // saved buildings always have a number
        String paved = planet.get("pavements", "");
        for (String p : paved.isEmpty() ? new String[0] : paved.split(";")) {
            surface.surfaceCells.setPavement(Integer.parseInt(p.split(",")[0]), Integer.parseInt(p.split(",")[1]));
        }
    }
}
