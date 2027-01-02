import Testing
@testable import LMPlayground

struct GreetingTests {
    @Test func greetsByTheHour() {
        for hour in 0..<24 {
            let expected: Greeting = switch hour {
            case 5...11: .morning
            case 12...17: .afternoon
            default: .evening
            }
            #expect(Greeting(hour: hour) == expected)
        }
    }

    @Test(arguments: Greeting.allCases)
    func eachNewChatGetsAnotherLine(greeting: Greeting) {
        for index in 0...12 {
            #expect(greeting.line(index).key != greeting.line(index + 1).key)
        }
    }

    @Test func tonightIsOnlyForTheEvening() {
        #expect(Greeting.evening.line(0).key == "What's on your mind tonight?")
        #expect(Greeting.morning.line(0).key == "What's on your mind today?")
        #expect(Greeting.afternoon.line(0).key == "What's on your mind today?")
    }
}
