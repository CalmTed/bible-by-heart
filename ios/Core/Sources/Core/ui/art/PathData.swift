import Foundation

/// Reads the path notation of SVG `d` attributes, in the absolute commands our artwork uses:
/// M (move), L (line), H and V (horizontal and vertical line), C (cubic curve) and Z (close).
/// Several coordinate groups after one command repeat it, an extra pair after M is a line,
/// as in SVG. Anything else is refused, so artwork never draws differently than it was drawn.
public enum PathData {
    /// What the commands are drawn into: a `CGPath`, or a recorder in tests.
    public protocol Sink {
        mutating func moveTo(_ x: Float, _ y: Float)
        mutating func lineTo(_ x: Float, _ y: Float)
        mutating func cubicTo(_ x1: Float, _ y1: Float, _ x2: Float, _ y2: Float, _ x: Float, _ y: Float)
        mutating func close()
    }

    public struct Refused: Error, CustomStringConvertible {
        public let description: String
    }

    public static func draw<S: Sink>(_ d: String, into sink: inout S) throws {
        let tokens = tokens(d)
        var i = 0
        var command: Character = " "
        var x: Float = 0
        var y: Float = 0
        func number() throws -> Float {
            guard i < tokens.count else { throw Refused(description: "path ends inside \(command): \(d)") }
            let token = tokens[i]
            i += 1
            guard let value = Float(token) else { throw Refused(description: "not a number after \(command): \(token)") }
            return value
        }
        while i < tokens.count {
            let token = tokens[i]
            if token.count == 1, let letter = token.first, letter.isLetter {
                command = letter
                i += 1
                if command == "Z" {
                    sink.close()
                    continue
                }
            } else if command == "M" {
                command = "L"
            } else if command == " " || command == "Z" {
                throw Refused(description: "a number without a command: \(token)")
            }
            switch command {
            case "M":
                x = try number()
                y = try number()
                sink.moveTo(x, y)
            case "L":
                x = try number()
                y = try number()
                sink.lineTo(x, y)
            case "H":
                x = try number()
                sink.lineTo(x, y)
            case "V":
                y = try number()
                sink.lineTo(x, y)
            case "C":
                let x1 = try number()
                let y1 = try number()
                let x2 = try number()
                let y2 = try number()
                x = try number()
                y = try number()
                sink.cubicTo(x1, y1, x2, y2, x, y)
            default:
                throw Refused(description: "unsupported path command \(command)")
            }
        }
    }

    private static let token = Pattern("[A-Za-z]|-?(?:[0-9]+\\.?[0-9]*|\\.[0-9]+)(?:[eE][-+]?[0-9]+)?")

    /// Commands and numbers; a number may follow another with no space when it starts with a sign.
    private static func tokens(_ d: String) -> [String] {
        token.matches(in: d).compactMap { $0.groups[0] }
    }
}
