package com.pisankus.glass.model;

import java.util.List;

/** One entry of the sidebar. */
public record Section(String id, String name, String icon, List<Module> modules) {
}
