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
}
