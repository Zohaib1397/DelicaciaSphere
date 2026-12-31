//
//  DelicaciaSphereApp.swift
//  DelicaciaSphere
//
//  Created by Zohaib Ahmed on 8/13/24.
//

import SwiftUI

@main
struct DelicaciaSphereApp: App {
    @UIApplicationDelegateAdaptor private var delegate: AppDelegate

    var body: some Scene {
        WindowGroup {
            RootView()
        }
        .backgroundTask(.appRefresh(Alerts.taskId)) { await Alerts.checkInBackground() }
    }
}
