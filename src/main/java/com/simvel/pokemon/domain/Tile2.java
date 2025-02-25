package com.simvel.pokemon.domain;

import java.util.*;

public class Tile2
{
        private final String id;
        private final String canonicalImage;
        public Tile2(String base64Representation) {
            this.id = UUID.randomUUID().toString().split("-")[1];
            this.canonicalImage = base64Representation;
        }

    public String getId()
    {
        return id;
    }

    public String getCanonicalImage()
    {
        return canonicalImage;
    }
}