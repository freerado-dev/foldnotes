// Asks for Touch ID or the Mac password. Exit code: 0 confirmed, 1 refused, 2 nothing to ask with.
import Foundation
import LocalAuthentication

let c = LAContext()
var e: NSError?
guard c.canEvaluatePolicy(.deviceOwnerAuthentication, error: &e) else { exit(2) }
c.evaluatePolicy(.deviceOwnerAuthentication, localizedReason: CommandLine.arguments.dropFirst().first ?? "odomknúť FoldNotes") { ok, _ in exit(ok ? 0 : 1) }
RunLoop.main.run()
