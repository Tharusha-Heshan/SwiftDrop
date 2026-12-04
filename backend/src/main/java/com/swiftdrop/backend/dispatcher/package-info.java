/**
 * Dispatcher: courier assignments and delivery zones.
 * Front door: this base package ({@link com.swiftdrop.backend.dispatcher.ZoneDirectory}, which the courier module
 * uses to tie each courier to a zone). Everything else is private.
 */
@org.springframework.modulith.ApplicationModule(displayName = "Dispatcher")
package com.swiftdrop.backend.dispatcher;
