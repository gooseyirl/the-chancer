import SwiftUI

@main
struct TheChancerApp: App {
    @StateObject private var controller = GameController()

    var body: some Scene {
        WindowGroup {
            RootView()
                .environmentObject(controller)
                .preferredColorScheme(.dark)
                .onAppear {
                    #if DEBUG
                    let args = ProcessInfo.processInfo.arguments
                    if let i = args.firstIndex(of: "-TCDemo"), i + 1 < args.count {
                        controller.runDemo(args[i + 1])
                    }
                    #endif
                }
        }
    }
}
