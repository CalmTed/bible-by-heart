import UIKit

/// Room beside a view in a column, where a stack view's margins do not fit, such as a title row
/// that reaches past the content's edge.
@MainActor
enum Inset {
    /// `view` in a frame that keeps `leading` and `trailing` room beside it; a negative room lets
    /// it reach past the frame.
    static func frame(_ view: UIView, leading: CGFloat, trailing: CGFloat) -> UIView {
        let frame = UIView()
        view.translatesAutoresizingMaskIntoConstraints = false
        frame.addSubview(view)
        NSLayoutConstraint.activate([
            view.topAnchor.constraint(equalTo: frame.topAnchor),
            view.bottomAnchor.constraint(equalTo: frame.bottomAnchor),
            view.leadingAnchor.constraint(equalTo: frame.leadingAnchor, constant: leading),
            view.trailingAnchor.constraint(equalTo: frame.trailingAnchor, constant: -trailing),
        ])
        return frame
    }
}
