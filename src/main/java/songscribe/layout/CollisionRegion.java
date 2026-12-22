package songscribe.layout;

/**
 * A sub-region of a composite element's bounding box used for collision detection, so that
 * higher stacking layers can nestle into the open space between sub-regions.
 *
 * @param yOffsetSs measured downward from the top edge of the mark
 */
public record CollisionRegion(double xOffsetSs, double yOffsetSs, double widthSs, double heightSs) {

    public CollisionRegion translateYSs(double dySs) {
        return new CollisionRegion(xOffsetSs, yOffsetSs + dySs, widthSs, heightSs);
    }

    /**
     * @param markXSs the X of the mark's left edge on the line
     * @return this region's footprint, absolute on the line
     */
    public Footprint footprintAt(double markXSs) {
        return new Footprint(markXSs + xOffsetSs, widthSs);
    }

    /**
     * @return the region's bottom edge, measured downward from the top edge of the mark
     */
    public double bottomYSs() {
        return yOffsetSs + heightSs;
    }
}
