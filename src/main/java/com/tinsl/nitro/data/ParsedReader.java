package com.tinsl.nitro.data;

import com.google.gson.JsonElement;

import java.io.BufferedReader;
import java.io.Reader;

/** Stands in for the reader of a file that has been parsed already. */
public final class ParsedReader extends BufferedReader {
    final JsonElement json;

    ParsedReader(JsonElement json) {
        super(Reader.nullReader(), 1);
        this.json = json;
    }
}
