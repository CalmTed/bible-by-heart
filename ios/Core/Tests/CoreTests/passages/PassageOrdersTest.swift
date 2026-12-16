import Core
import XCTest

final class PassageOrdersTest: XCTestCase {
    func testEveryOrderIsOfferedOnceWithANameOfItsOwn() {
        let orders = PassageOrders.choices.map(\.order)
        XCTAssertEqual(Set(PassageOrder.allCases), Set(orders))
        XCTAssertEqual(orders.count, Set(orders).count)
        let names = PassageOrders.choices.map(\.name)
        XCTAssertEqual(names.count, Set(names).count)
    }

    func testTheAddressOrderIsOfferedFirst() {
        XCTAssertEqual(.address, PassageOrders.choices.first?.order)
    }
}
