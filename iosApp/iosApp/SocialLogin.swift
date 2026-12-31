import AuthenticationServices
import CryptoKit
import GoogleSignIn
import Shared
import UIKit

/// The screens of Google and Apple, for IosSocialLogin (Kotlin), which logs in to Firebase with what they answer.
final class SocialLogin: NSObject, SocialLoginScreens {

    private var appleCompletion: ((SocialTokens?, Bool) -> Void)?
    private var appleNonce = ""

    private init(clientID: String) {
        super.init()
        GIDSignIn.sharedInstance.configuration = GIDConfiguration(clientID: clientID)
    }

    /// Nil, and then the app doesn't show the buttons, until the login is set up; the README has the steps.
    static func make() -> SocialLogin? {
        guard let url = Bundle.main.url(forResource: "GoogleService-Info", withExtension: "plist"),
              let firebase = NSDictionary(contentsOf: url),
              let clientID = firebase["CLIENT_ID"] as? String,
              let scheme = firebase["REVERSED_CLIENT_ID"] as? String else { return nil }
        let types = Bundle.main.object(forInfoDictionaryKey: "CFBundleURLTypes") as? [[String: Any]] ?? []
        // Google's library stops the app without it.
        guard types.flatMap({ $0["CFBundleURLSchemes"] as? [String] ?? [] }).contains(scheme) else {
            print("The login with Google and Apple is off: set GOOGLE_REVERSED_CLIENT_ID in Config.xcconfig to \(scheme)")
            return nil
        }
        return SocialLogin(clientID: clientID)
    }

    func open(provider: SocialProvider, completion: @escaping (SocialTokens?, KotlinBoolean) -> Void) {
        let done: (SocialTokens?, Bool) -> Void = { completion($0, KotlinBoolean(bool: $1)) }
        if provider == .apple { openApple(done) } else { openGoogle(done) }
    }

    func logOut() {
        GIDSignIn.sharedInstance.signOut()
    }

    private func openGoogle(_ completion: @escaping (SocialTokens?, Bool) -> Void) {
        guard let presenter = Self.topViewController else { return completion(nil, false) }
        GIDSignIn.sharedInstance.signIn(withPresenting: presenter) { result, error in
            guard let user = result?.user, let idToken = user.idToken?.tokenString else {
                return completion(nil, (error as? GIDSignInError)?.code == .canceled)
            }
            completion(
                SocialTokens(
                    idToken: idToken,
                    accessToken: user.accessToken.tokenString,
                    rawNonce: nil,
                    authorizationCode: nil,
                    name: user.profile?.givenName
                ),
                false
            )
        }
    }

    private func openApple(_ completion: @escaping (SocialTokens?, Bool) -> Void) {
        // A second tap while the first one is still open.
        appleCompletion?(nil, true)
        appleCompletion = completion
        appleNonce = UUID().uuidString + UUID().uuidString
        let request = ASAuthorizationAppleIDProvider().createRequest()
        request.requestedScopes = [.email, .fullName]
        request.nonce = SHA256.hash(data: Data(appleNonce.utf8)).map { String(format: "%02x", $0) }.joined()
        let controller = ASAuthorizationController(authorizationRequests: [request])
        controller.delegate = self
        controller.presentationContextProvider = self
        controller.performRequests()
    }

    private func finishApple(_ tokens: SocialTokens?, isCancelled: Bool) {
        let completion = appleCompletion
        appleCompletion = nil
        completion?(tokens, isCancelled)
    }

    private static var window: UIWindow? {
        UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }.flatMap(\.windows).first(where: \.isKeyWindow)
    }

    private static var topViewController: UIViewController? {
        var controller = window?.rootViewController
        while let presented = controller?.presentedViewController { controller = presented }
        return controller
    }
}

extension SocialLogin: ASAuthorizationControllerDelegate, ASAuthorizationControllerPresentationContextProviding {

    func presentationAnchor(for controller: ASAuthorizationController) -> ASPresentationAnchor {
        Self.window ?? ASPresentationAnchor()
    }

    func authorizationController(controller: ASAuthorizationController, didCompleteWithAuthorization authorization: ASAuthorization) {
        guard let apple = authorization.credential as? ASAuthorizationAppleIDCredential,
              let idToken = apple.identityToken.flatMap({ String(data: $0, encoding: .utf8) }) else {
            return finishApple(nil, isCancelled: false)
        }
        finishApple(
            SocialTokens(
                idToken: idToken,
                accessToken: nil,
                rawNonce: appleNonce,
                authorizationCode: apple.authorizationCode.flatMap { String(data: $0, encoding: .utf8) },
                // Apple only tells it the first time.
                name: apple.fullName?.givenName
            ),
            isCancelled: false
        )
    }

    func authorizationController(controller: ASAuthorizationController, didCompleteWithError error: Error) {
        print("Sign in with Apple error: \(error.localizedDescription)")
        finishApple(nil, isCancelled: (error as? ASAuthorizationError)?.code == .canceled)
    }
}
