import SwiftUI
import Shared

struct ContentView: View {
    var body: some View {
        MainComposeView().ignoresSafeArea()
    }
}

struct ContentView_Previews: PreviewProvider {
    static var previews: some View {
        ContentView()
    }
}

struct MainComposeView: UIViewControllerRepresentable {
    
    func makeUIViewController(context: Context) -> UIViewController {
        return MainViewControllerKt.MainViewController()
    }
    
    func updateUIViewController(_ vc: UIViewController, context: Context)  {
        
    }
    
}
