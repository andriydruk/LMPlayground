import Foundation
import Testing
@testable import LMPlayground

struct DownloadProgressTests {
    /// Digits as "0", so only the shape of the text is compared.
    private func shape(_ text: String) -> String {
        String(text.map { $0.isNumber ? "0" : $0 })
    }

    @Test func sizeKeepsItsShapeAsItCountsUp() {
        let shapes = [0, 5_000_000, 950_000_000, 1_000_000_000, 1_200_000_000, 3_110_000_000].map {
            shape(DownloadManager.Progress(received: $0, expected: 3_110_000_000).sizeText)
        }
        #expect(Set(shapes).count == 1, "\(shapes)")
    }

    @Test func smallDownloadsCountInTheTotalsUnit() {
        let shapes = [100_000_000, 200_500_000, 484_000_000].map {
            shape(DownloadManager.Progress(received: $0, expected: 484_000_000).sizeText)
        }
        #expect(Set(shapes).count == 1, "\(shapes)")
    }

    @Test func paceIsEmptyUntilTheSpeedIsKnown() {
        #expect(DownloadManager.Progress(received: 1, expected: 10).paceText.isEmpty)
    }

    @Test func remainingTimeIsRounded() {
        func pace(_ seconds: Int64) -> String {
            DownloadManager.Progress(received: 0, expected: seconds * 20_000_000, bytesPerSecond: 20_000_000).paceText
        }
        #expect(pace(178) == pace(182))
        #expect(pace(41) == pace(45))
        #expect(pace(41) != pace(46))
    }
}
