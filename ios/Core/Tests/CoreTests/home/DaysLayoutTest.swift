import Core
import XCTest

final class DaysLayoutTest: XCTestCase {
    /// `form`'s days up to a Wednesday, every one trained but Mondays.
    private func days(_ form: DaysForm) throws -> HomeDays {
        let today = try LocalTimes.date("2026-12-09")
        let first = WeekTotals.firstDay(today, weeks: form.weeks)
        return HomeDays(
            form: form,
            days: (0..<form.weeks * 7).map { i in
                let date = first.plusDays(Int64(i))
                let trained = i % 7 != 0 && date <= today
                return DayTotal(date: date, total: trained ? i % 5 + 1 : 0, trained: trained)
            },
            metric: .verses, today: today)
    }

    private func layout(_ form: DaysForm, width: Float = 350, height: Float = 260) throws -> DaysLayout {
        DaysLayout(try days(form), width: width, height: height, nameHeight: 16, numberHeight: 16)
    }

    func testADaysNumberIsShownWholeUnderAThousand() {
        XCTAssertEqual("0", DaysLayout.number(0))
        XCTAssertEqual("999", DaysLayout.number(999))
    }

    func testThousandsAreRoundedToAK() {
        XCTAssertEqual("1k", DaysLayout.number(1000))
        XCTAssertEqual("1k", DaysLayout.number(1499))
        XCTAssertEqual("2k", DaysLayout.number(1500))
        XCTAssertEqual("12k", DaysLayout.number(12_345))
    }

    func testTheBarsShowTheWholeWeekAndAHeatmapEndsToday() throws {
        XCTAssertEqual(7, try layout(.week).boxes.count)
        XCTAssertEqual(31, try layout(.month).boxes.count)
        XCTAssertEqual(108, try layout(.months).boxes.count)
        for form in [DaysForm.month, .months] {
            XCTAssertEqual(try LocalTimes.date("2026-12-09"), try layout(form).boxes.last?.day.date)
        }
    }

    func testEveryDayStaysInsideTheChartAndApartFromTheOthers() throws {
        let sizes: [(Float, Float)] = [(350, 260), (280, 130), (700, 500)]
        for form in DaysForm.allCases {
            for (width, height) in sizes {
                let boxes = try layout(form, width: width, height: height).boxes
                for box in boxes {
                    XCTAssertTrue(box.left >= 0 && box.top >= 0, "\(form): \(box)")
                    XCTAssertTrue(box.right <= width && box.bottom <= height, "\(form): \(box)")
                    XCTAssertTrue(box.width > 0 && box.height > 0, "\(form): \(box)")
                }
                for a in boxes {
                    for b in boxes where a.day.date < b.day.date {
                        let beside = a.right <= b.left || b.right <= a.left
                        XCTAssertTrue(beside || a.bottom <= b.top || b.bottom <= a.top, "\(form): \(a) over \(b)")
                    }
                }
            }
        }
    }

    func testTheBiggestDaysBarIsTheTallestAndAnEmptyOneTheLowest() throws {
        let boxes = try layout(.week).boxes
        XCTAssertEqual(136, boxes.map(\.height).max() ?? 0, accuracy: 0.01)
        XCTAssertEqual(24, boxes[0].height, accuracy: 0.01)
    }

    func testATouchInTheMiddleOfATrainedDayFindsItAndAnEmptyDayDoesNotAnswer() throws {
        for form in DaysForm.allCases {
            let layout = try layout(form)
            for box in layout.boxes {
                XCTAssertEqual(box.day.trained ? box.day : nil, layout.dayAt(box.midX, box.midY), "\(form)")
            }
        }
    }

    func testATouchOutsideTheDaysFindsNone() throws {
        for form in DaysForm.allCases {
            let layout = try layout(form)
            XCTAssertNil(layout.dayAt(-1, 100))
            XCTAssertNil(layout.dayAt(350, 100))
            XCTAssertNil(layout.dayAt(.nan, .nan))
        }
        XCTAssertNil(try layout(.month).dayAt(175, 255), "the name under a month's column is no day")
        XCTAssertNil(try layout(.months).dayAt(175, 2))
        XCTAssertNil(try layout(.week, width: 0).dayAt(0, 0))
    }

    func testWithNoRoomNothingIsDrawn() throws {
        for form in DaysForm.allCases { XCTAssertTrue(try layout(form, height: 10).boxes.isEmpty) }
    }

    func testTheLeastHeightStillShowsEveryForm() throws {
        for form in DaysForm.allCases {
            let least = try layout(form).leastHeight
            XCTAssertTrue((80...130).contains(least), "\(form): \(least)")
            XCTAssertTrue(try layout(form, height: least).boxes.allSatisfy { $0.width >= 11 }, "\(form)")
        }
    }

    func testOnALowScreenAMonthsColumnsKeepTheirWidthForTheNames() throws {
        let low = try layout(.month, height: try layout(.month).leastHeight)
        XCTAssertEqual(try layout(.month).step, low.step, accuracy: 0.01)
    }

    func testTheDaysGrowInFromTheOldestToTheirFullSize() throws {
        for form in DaysForm.allCases {
            let layout = try layout(form)
            let last = layout.boxes.count - 1
            XCTAssertEqual(layout.boxes[last], layout.grown(last, 1))
            let first = layout.grown(0, 0.5).height / layout.boxes[0].height
            XCTAssertGreaterThanOrEqual(first, layout.grown(last, 0.5).height / layout.boxes[last].height, "\(form)")
        }
        XCTAssertEqual(24, try layout(.week).grown(4, 0).height, accuracy: 0.01, "a bar starts as an empty day's")
        XCTAssertEqual(0, try layout(.month).grown(4, 0).height, accuracy: 0.01, "a cell starts from nothing")
    }

    func testAChangingDayGoesFromItsOldPlaceToItsNewOne() throws {
        let from = try layout(.week).boxes[2]
        let to = try XCTUnwrap(try layout(.month).boxes.last)
        XCTAssertEqual(from.day.date, to.day.date)
        XCTAssertEqual(from.left, DaysLayout.between(from, to, 0).left, accuracy: 0.01)
        XCTAssertEqual(to, DaysLayout.between(from, to, 1))
    }
}
