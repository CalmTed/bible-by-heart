import Core
import UIKit

/// Home: the picture (see `HomePicture`), in color once today is trained and only its outline
/// before, the app's name and the days trained in a row under it; settings and the bug at the
/// top; the toolbar at the bottom (see `HomeToolbar`). The days trained fill the room between the
/// name and the toolbar, in the form that fits how much the person trains (see `DaysChart`), with
/// a summary line under them once any of them is trained. On a day a milestone is reached, a
/// celebration block naming it stands in place of that line; a tap on it bursts confetti with a happy vibration, as often as it is tapped.
///
/// `loadSummary` hands over what it shows, on the main thread; it is asked each time home comes
/// into sight, so a session just finished shows at once. Train runs `train`, or `addPassages`
/// when there are no passages to train. With more than one train mode turned on, Train first
/// grows into a sheet of them (see `TrainModeSheet`) and runs `train` with the chosen mode's id;
/// otherwise it runs `train` with nil, for the active mode. Passages runs `passages`, Stats
/// `stats`, the sliders `settings` and the bug `report`. A tap on a trained day runs
/// `openDay` with that day. Fedir's messages show under the top row (see `HomeMessagesView`),
/// from `loadMessages`; a closed one is kept by `closeMessage`.
@MainActor
final class HomeScreen: Screen {
    private let theme: () -> Theme
    private let clock: FrameClock
    private let strings: Strings
    private let loadSummary: (_ onLoaded: @escaping (Result<HomeSummary, any Error>) -> Void) -> Void
    private let loadMessages: (_ onLoaded: @escaping (KeptMessages) -> Void) -> Void
    private let closeMessage: (_ id: String) -> Void
    let train: (_ trainModeId: String?) -> Void
    let addPassages: () -> Void
    let passages: () -> Void
    let stats: () -> Void
    let openDay: (LocalDate) -> Void
    let settings: () -> Void
    let report: () -> Void

    /// What home shows; nil until it is first loaded.
    private(set) var summary: HomeSummary?

    /// Counts the loads asked for, so only the newest one's answer is shown.
    private var loads = 0

    private var builtTheme: Theme?
    private var root: HomeRoot?
    private var messages: HomeMessagesView?
    private var picture: UIView?
    private var days: Label?
    private var chart: DaysChart?
    private var daysLine: Label?
    private var celebration: CelebrationLabel?
    private var confetti: Confetti?
    private var toolbar: HomeToolbar?
    private var modeSheet: TrainModeSheet?
    private var allParts: [UIView] = []

    /// The picture on screen, and whether it is the trained-today one.
    private var pictureKind: HomePicture.Kind?
    private var pictureTrained = false
    private var pictureSettle: AnimatedValue?

    /// Home opened before its picture was there: the picture settles in as it shows.
    private var settlesIn = false

    init(
        kind: String,
        theme: @escaping () -> Theme,
        clock: FrameClock,
        strings: Strings,
        loadSummary: @escaping (_ onLoaded: @escaping (Result<HomeSummary, any Error>) -> Void) -> Void,
        loadMessages: @escaping (_ onLoaded: @escaping (KeptMessages) -> Void) -> Void,
        closeMessage: @escaping (_ id: String) -> Void,
        train: @escaping (_ trainModeId: String?) -> Void,
        addPassages: @escaping () -> Void,
        passages: @escaping () -> Void,
        stats: @escaping () -> Void,
        openDay: @escaping (LocalDate) -> Void,
        settings: @escaping () -> Void,
        report: @escaping () -> Void
    ) {
        self.theme = theme
        self.clock = clock
        self.strings = strings
        self.loadSummary = loadSummary
        self.loadMessages = loadMessages
        self.closeMessage = closeMessage
        self.train = train
        self.addPassages = addPassages
        self.passages = passages
        self.stats = stats
        self.openDay = openDay
        self.settings = settings
        self.report = report
        super.init(kind: kind)
    }

    override func parts() -> [UIView] { allParts }

    /// Starts training, asking first which train mode when there is more than one, or opens the
    /// passages to add some when there is nothing to train.
    func trainOrAdd() {
        if summary?.hasPassages == false {
            addPassages()
        } else if let summary, summary.choosesTrainMode {
            showTrainModes(summary)
        } else {
            train(nil)
        }
    }

    /// Starts training with the train mode `id`.
    func chooseTrainMode(_ id: String) { train(id) }

    /// Grows the Train button into the sheet of train modes; one sheet at a time.
    private func showTrainModes(_ summary: HomeSummary) {
        guard let root, let toolbar, let theme = builtTheme else { return }
        if let shown = modeSheet, shown.superview != nil, !shown.isClosing { return }
        let sheet = TrainModeSheet(
            theme: theme, clock: clock, strings: strings,
            modes: summary.trainModes, active: summary.activeTrainModeId,
            from: toolbar.trainButton
        ) { [weak self] id in self?.chooseTrainMode(id) }
        modeSheet = sheet
        sheet.show(in: root, side: CGFloat(Metrics.spaceL), bottom: root.toolbarBottom)
    }

    /// Shows `summary`: the picture's look, the days in a row, and what Train does.
    func show(_ summary: HomeSummary) {
        self.summary = summary
        showPicture(trainedToday: summary.streak.today)
        if let days {
            days.show(DaysInARow.text(strings, summary.streak.days))
            days.alpha = 1
        }
        toolbar?.showTrain(hasPassages: summary.hasPassages)
        if let days = summary.days { showDays(days) }
        showMilestone(summary.milestone)
        root?.setNeedsLayout()
    }

    /// Puts the block celebrating `milestone` in place of the days' summary line; nil brings the line back.
    private func showMilestone(_ milestone: Milestone?) {
        guard let celebration, let daysLine else { return }
        guard let milestone else {
            celebration.isHidden = true
            daysLine.isHidden = false
            daysLine.alpha = (daysLine.text ?? "").isEmpty ? 0 : 1
            return
        }
        celebration.text = MilestoneText.celebration(strings, milestone)
        celebration.isHidden = false
        daysLine.isHidden = true
    }

    /// Bursts confetti from the celebration block, with a happy vibration when the person lets the app vibrate.
    func celebrate() {
        guard let celebration, let confetti else { return }
        confetti.burst(from: celebration)
        if summary?.haptics != false { HappyVibration.play() }
    }

    /// Shows `days` and their summary line, which keeps its room while there is nothing to sum up.
    private func showDays(_ days: HomeDays) {
        if let chart {
            chart.show(days, haptics: summary?.haptics != false)
            chart.alpha = 1
        }
        if let daysLine {
            let text = daysSummary(days)
            daysLine.show(text ?? "")
            daysLine.alpha = text == nil ? 0 : 1
        }
    }

    /// What `days` add up to and how many were trained; nil before any of them is.
    private func daysSummary(_ days: HomeDays) -> String? {
        if days.daysTrained == 0 { return nil }
        let totals =
            switch days.metric {
            case .verses: "home_week_verses"
            case .minutes: "home_week_minutes"
            case .sessions: "home_week_sessions"
            }
        return strings.format("home_week_summary", strings.plural(totals, days.total), strings.plural("home_week_days", days.daysTrained))
    }

    /// Draws today's picture in color when `trainedToday`, else its outline. Its paths are long,
    /// so the picture is built again only when it or its look changes.
    private func showPicture(trainedToday: Bool) {
        guard let theme = builtTheme, let holder = picture else { return }
        let kind = HomePicture.kind(SeasonDay.get())
        if holder.subviews.isEmpty || pictureKind != kind || pictureTrained != trainedToday {
            holder.subviews.forEach { $0.removeFromSuperview() }
            let effect = HomePicture.tapEffect(kind, trainedToday: trainedToday, lineColor: theme.palette.text)
            let tapped = TapArtworkView(clock: clock, effect: effect, theme: theme) { [weak self] in
                if self?.summary?.haptics != false { TapTick.play() }
            }
            // The name under it says the same: VoiceOver skips the picture.
            tapped.isAccessibilityElement = false
            tapped.frame = holder.bounds
            tapped.autoresizingMask = [.flexibleWidth, .flexibleHeight]
            holder.addSubview(tapped)
            pictureKind = kind
            pictureTrained = trainedToday
        }
        holder.alpha = 1
        if settlesIn { settleIn(holder) }
    }

    /// The toolbar rises, the picture settles and the days trained grow in.
    override func opened() {
        toolbar?.riseIn()
        chart?.growIn()
        if let picture, picture.alpha == 1 { settleIn(picture) } else { settlesIn = true }
    }

    /// Lets the picture settle from a little larger to its size.
    private func settleIn(_ picture: UIView) {
        settlesIn = false
        let settle = AnimatedValue(clock: clock, initial: 1, threshold: 0.001) { [weak picture] scale in
            picture?.transform = CGAffineTransform(scaleX: CGFloat(scale), y: CGFloat(scale))
        }
        pictureSettle = settle
        settle.snapTo(Motion.pictureStartScale)
        settle.animateTo(1, spring: Motion.gentle) { [weak self] in self?.pictureSettle = nil }
    }

    override func createView() -> UIView {
        let theme = theme()
        builtTheme = theme
        let p = theme.palette

        let root = HomeRoot()
        root.backgroundColor = theme.color(p.background)
        self.root = root

        let sliders = IconButton(
            clock: clock,
            icon: ArtworkView(SettingsIcon.of(p.textSecond), theme: theme, height: IconButton.icon),
            description: strings("home_settings")
        ) { [weak self] in self?.settings() }
        let top = ReportButton.titleRow(
            theme: theme, clock: clock, strings: strings, title: UIView(),
            open: { [weak self] in
                self?.report()
            }, actions: [sliders])

        let messages = HomeMessagesView(
            theme: theme, clock: clock, strings: strings,
            load: { [weak self] onLoaded in self?.loadMessages(onLoaded) },
            close: { [weak self] id in self?.closeMessage(id) }
        )
        messages.onChange = { [weak root] in root?.setNeedsLayout() }
        self.messages = messages

        let picture = UIView()
        picture.alpha = 0
        self.picture = picture
        let name = Label(theme: theme, style: .display, text: strings("app_name"))
        name.textAlignment = .center
        name.accessibilityTraits = .header
        let days = Label(theme: theme, style: .body, color: p.textSecond)
        days.textAlignment = .center
        days.alpha = 0
        self.days = days
        let block = UIView()
        for part in [picture, name, days] { block.addSubview(part) }

        let chart = DaysChart(theme: theme, clock: clock, strings: strings) { [weak self] day in self?.openDay(day.date) }
        chart.alpha = 0
        chart.onFormChanged = { [weak self] in self?.root?.setNeedsLayout() }
        self.chart = chart
        let line = Label(theme: theme, style: .caption, color: p.textSecond)
        line.textAlignment = .center
        line.alpha = 0
        daysLine = line
        let celebration = CelebrationLabel(theme: theme, clock: clock) { [weak self] in self?.celebrate() }
        celebration.isHidden = true
        self.celebration = celebration
        let trained = UIView()
        for part in [chart, line, celebration] { trained.addSubview(part) }

        let toolbar = HomeToolbar(
            theme: theme, clock: clock, strings: strings,
            passages: { [weak self] in self?.passages() },
            train: { [weak self] in self?.trainOrAdd() },
            stats: { [weak self] in self?.stats() }
        )
        self.toolbar = toolbar
        let confetti = Confetti(theme: theme, clock: clock)
        self.confetti = confetti
        for part in [top, messages, block, trained, toolbar, confetti] { root.addSubview(part) }

        root.place = { [weak self] root in
            self?.layOut(root, top: top, block: block, name: name, trained: trained)
        }
        root.onShown = { [weak self] in self?.load() }
        root.addSubview(DayFollower { [weak self] in self?.load() })

        allParts = [top, messages, block, trained, toolbar]
        if let summary { show(summary) }
        return root
    }

    /// Lays out the screen in `root`'s bounds: the top row, the picture's block, the days trained and the
    /// toolbar. The picture is a share of the screen, so it is a picture on a small phone and not
    /// a stamp on a wide screen; on a short screen it gives up room first, so the days trained still
    /// fit above the toolbar. The room left over goes a quarter above the picture and the rest to
    /// the days trained below it.
    private func layOut(_ root: HomeRoot, top: UIView, block: UIView, name: UILabel, trained: UIView) {
        guard let theme = builtTheme, let picture, let days, let chart, let daysLine, let celebration, let toolbar, let confetti else {
            return
        }
        let bounds = root.bounds
        let safe = root.safeAreaInsets
        let edge = CGFloat(Metrics.screenEdge)
        let width = bounds.width - 2 * edge

        let side = CGFloat(Metrics.spaceL)
        root.toolbarBottom = CGFloat(BottomInset.gap) + safe.bottom
        let toolbarHeight = CGFloat(HomeToolbar.height)
        place(
            toolbar,
            CGRect(x: side, y: bounds.height - root.toolbarBottom - toolbarHeight, width: bounds.width - 2 * side, height: toolbarHeight))
        confetti.frame = bounds

        let first = safe.top + CGFloat(TopInset.gap)
        let last = bounds.height - root.toolbarBottom - toolbarHeight
        let topHeight = CGFloat(IconButton.size)
        let reach = ReportButton.reach
        place(top, CGRect(x: edge, y: first, width: width + reach, height: topHeight))
        let messagesHeight = messages?.height(forWidth: width) ?? 0
        let messagesRoom = messagesHeight == 0 ? 0 : CGFloat(Metrics.spaceS) + messagesHeight
        if let messages {
            place(messages, CGRect(x: edge, y: first + topHeight + CGFloat(Metrics.spaceS), width: width, height: messagesHeight))
        }

        let nameHeight = name.sizeThatFits(CGSize(width: width, height: .greatestFiniteMagnitude)).height
        let daysHeight = days.sizeThatFits(CGSize(width: width, height: .greatestFiniteMagnitude)).height
        // The line keeps its room while it has nothing to say.
        let lineHeight =
            daysLine.isHidden
            ? 0
            : max(
                daysLine.sizeThatFits(CGSize(width: width, height: .greatestFiniteMagnitude)).height, theme.font(.caption).lineHeight
            )
        let celebrationHeight =
            celebration.isHidden
            ? 0
            : celebration.systemLayoutSizeFitting(
                CGSize(width: width, height: UIView.layoutFittingCompressedSize.height),
                withHorizontalFittingPriority: .required, verticalFittingPriority: .fittingSizeLevel
            ).height
        let below =
            CGFloat(Metrics.spaceXXL) + CGFloat(Metrics.spaceL)
            + (daysLine.isHidden ? 0 : CGFloat(Metrics.spaceS) + lineHeight)
            + (celebration.isHidden ? 0 : CGFloat(Metrics.spaceM) + celebrationHeight)
        let around = CGFloat(Metrics.spaceS) + nameHeight + CGFloat(Metrics.spaceXS) + daysHeight
        let room = last - first - topHeight - messagesRoom

        // The room above the picture and the chart's height when the picture is `logo` high.
        func share(_ logo: CGFloat) -> (above: CGFloat, chart: CGFloat) {
            let left = max(room - logo - around - below, 0)
            return (left * Self.above / (Self.above + Self.belowShare), left * Self.belowShare / (Self.above + Self.belowShare))
        }
        var logo = Core.HomeScreen.logoHeight(Int(bounds.width), Int(bounds.height), density: 1)
        for _ in 0..<Core.HomeScreen.shrinkTries {
            let shrunk = Core.HomeScreen.shrunkLogo(
                logo: logo, chart: Int(share(CGFloat(logo)).chart), least: Int(chart.leastHeight.rounded(.up)),
                gone: Int(Core.HomeScreen.logoGone)
            )
            if shrunk == logo { break }
            logo = shrunk
        }
        let logoHeight = CGFloat(logo)
        let (above, chartHeight) = share(logoHeight)

        let blockTop = first + topHeight + messagesRoom + above
        let blockHeight = logoHeight + around
        place(block, CGRect(x: edge, y: blockTop, width: width, height: blockHeight))
        let logoWidth = logoHeight * CGFloat(HomePicture.ratio)
        place(picture, CGRect(x: (width - logoWidth) / 2, y: 0, width: logoWidth, height: logoHeight))
        picture.isHidden = logo == 0
        name.frame = CGRect(x: 0, y: logoHeight + CGFloat(Metrics.spaceS), width: width, height: nameHeight)
        days.frame = CGRect(x: 0, y: name.frame.maxY + CGFloat(Metrics.spaceXS), width: width, height: daysHeight)

        let trainedTop = blockTop + blockHeight + CGFloat(Metrics.spaceXXL)
        let trainedHeight = last - CGFloat(Metrics.spaceL) - trainedTop
        place(trained, CGRect(x: edge, y: trainedTop, width: width, height: max(trainedHeight, 0)))
        chart.frame = CGRect(x: 0, y: 0, width: width, height: chartHeight)
        var y = chartHeight
        if !daysLine.isHidden {
            y += CGFloat(Metrics.spaceS)
            daysLine.frame = CGRect(x: 0, y: y, width: width, height: lineHeight)
            y += lineHeight
        }
        if !celebration.isHidden {
            y += CGFloat(Metrics.spaceM)
            celebration.frame = CGRect(x: 0, y: y, width: width, height: celebrationHeight)
        }
    }

    /// Sets `view`'s place through its bounds and center, so a transform on it, a rise or a
    /// settle, keeps its place.
    private func place(_ view: UIView, _ frame: CGRect) {
        view.bounds = CGRect(origin: .zero, size: frame.size)
        view.center = CGPoint(x: frame.midX, y: frame.midY)
    }

    private func load() {
        loads += 1
        let asked = loads
        loadSummary { [weak self] loaded in
            guard let self, asked == self.loads else { return }
            switch loaded {
            case .success(let summary): self.show(summary)
            // The failure is in the device log. Home is never left without its picture: the
            // outline until a load succeeds.
            case .failure: if self.summary == nil { self.showPicture(trainedToday: false) }
            }
        }
    }

    /// The room left over goes a quarter above the picture and the rest to the days trained below it.
    private static let above: CGFloat = 1
    private static let belowShare: CGFloat = 3
}

/// Home's own view: lays out its parts through `place` and tells `onShown` each time it comes
/// into a window, and while there each time its data changes (`ShownData`). `toolbarBottom` is the room under the toolbar, which the train mode sheet keeps too.
@MainActor
private final class HomeRoot: UIView {
    var place: (HomeRoot) -> Void = { _ in }
    var onShown: () -> Void = {}
    private let shown = ShownData()
    var toolbarBottom: CGFloat = 0

    override func layoutSubviews() {
        super.layoutSubviews()
        place(self)
    }

    override func safeAreaInsetsDidChange() {
        super.safeAreaInsetsDidChange()
        setNeedsLayout()
    }

    override func didMoveToWindow() {
        super.didMoveToWindow()
        shown.moved(self) { [weak self] in self?.onShown() }
    }
}
