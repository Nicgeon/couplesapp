package com.couplesapp.ws

/** Live-Meldungen für Minispiele: nur „bei diesem Spiel hat sich etwas geändert“ (Kennung und Zustand), nie Spielinhalte. Die App holt den Stand dann selbst. */
object GameSocketRegistry : SocketRegistry(4)
