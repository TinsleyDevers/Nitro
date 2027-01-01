package com.tinsl.nitro.culling;

/** Implemented by entities and block entities, holds what is known about whether they can be seen. */
public interface Hideable {
    Visibility nitro$visibility();
}
