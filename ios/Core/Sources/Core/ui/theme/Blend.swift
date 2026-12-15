/// The color `t` of the way from `from` to `to`, channel by channel, alpha included.
public func blend(_ from: UInt32, _ to: UInt32, _ t: Float) -> UInt32 {
    func channel(_ shift: UInt32) -> UInt32 {
        let a = Int((from >> shift) & 0xFF)
        let b = Int((to >> shift) & 0xFF)
        return UInt32(Int(Float(a) + Float(b - a) * t) & 0xFF)
    }
    return channel(24) << 24 | channel(16) << 16 | channel(8) << 8 | channel(0)
}
