import Core
import XCTest

final class AppleNonceTest: XCTestCase {
    func testAppleIsAskedOverTheHexHashTheServerMakesOfTheRawNonce() {
        XCTAssertEqual("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", AppleNonce(raw: "abc").hashed)
    }

    func testEverySignInHasItsOwnNonce() {
        XCTAssertNotEqual(AppleNonce().raw, AppleNonce().raw)
    }
}
