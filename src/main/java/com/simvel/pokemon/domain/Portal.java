package com.simvel.pokemon.domain;

public class Portal {
    private final RoomNode targetNode;
    private final Direction direction;
    private final double overlapScore; // Confidence measure of overlap
    private final boolean isPreliminary; // True if not yet confirmed

    public Portal(RoomNode targetNode, Direction direction, double overlapScore, boolean isPreliminary) {
        this.targetNode = targetNode;
        this.direction = direction;
        this.overlapScore = overlapScore;
        this.isPreliminary = isPreliminary;
    }

    // Getters
    public RoomNode getTargetNode() {
        return targetNode;
    }

    public Direction getDirection() {
        return direction;
    }

    public double getOverlapScore() {
        return overlapScore;
    }

    public boolean isPreliminary() {
        return isPreliminary;
    }
    
    @Override
    public String toString() {
        return "Portal{" +
               "targetNode=" + targetNode.getAlias() +
               ", direction=" + direction +
               ", overlapScore=" + overlapScore +
               ", preliminary=" + isPreliminary +
               '}';
    }
}