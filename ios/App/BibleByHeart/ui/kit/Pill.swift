import UIKit

/// The ends of a pill. Android's shapes bring a radius larger than half the height down to it;
/// Core Animation does not, and a layer given the kit's pill radius ends in points. So a pill's
/// layers are rounded to their own half height each time their size is set.
enum Pill {
    static func round(_ layers: CALayer...) {
        for layer in layers { layer.cornerRadius = min(layer.bounds.height, layer.bounds.width) / 2 }
    }
}
