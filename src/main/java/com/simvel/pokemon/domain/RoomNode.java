package com.simvel.pokemon.domain;

import java.util.*;

public class RoomNode {
    private final int id;
    private String alias;
    private final List<RoomNode> connectedNodes;
    private final List<List<Tile>> tokenGrid;
    private final Set<String> attributes;

    public RoomNode(int id, String alias, List<List<Tile>> tokenGrid) {
        this.id = id;
        this.alias = alias;
        this.tokenGrid = tokenGrid;
        this.connectedNodes = new ArrayList<>();
        this.attributes = new HashSet<>();
    }

    // Connect this node to another; assuming bidirectional connection
    public void addConnectedNode(RoomNode node) {
        if (!connectedNodes.contains(node)) {
            connectedNodes.add(node);
            node.addConnectedNodeUnidirectional(this);
        }
    }
    
    // Helper for bidirectional linking without infinite recursion
    private void addConnectedNodeUnidirectional(RoomNode node) {
        if (!connectedNodes.contains(node)) {
            connectedNodes.add(node);
        }
    }

    // Add an attribute
    public void addAttribute(String attribute) {
        attributes.add(attribute);
    }
    
    @Override
    public String toString() {
        return "RoomNode{id=" + id + ", alias='" + alias + "'}";
    }

    public String getAlias()
    {
        return this.alias;
    }

    public List<List<Tile>> getTokenGrid()
    {
        return tokenGrid;
    }
}
