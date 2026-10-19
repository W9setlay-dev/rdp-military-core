package com.rdp.militarycore.faction;

import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class FactionRelationMatrixTest {
    @Test
    public void defaultsToNeutralAndTreatsSelfAsAllied() {
        FactionRelationMatrix matrix = new FactionRelationMatrix();

        assertEquals(FactionRelation.NEUTRAL, matrix.getRelation("rdp:blue", "rdp:red"));
        assertEquals(FactionRelation.ALLIED, matrix.getRelation("rdp:blue", "rdp:blue"));
        assertFalse(matrix.areHostile("rdp:blue", "rdp:blue"));
    }

    @Test
    public void relationIsSymmetricAndCanChange() {
        FactionRelationMatrix matrix = new FactionRelationMatrix();

        matrix.setRelation("rdp:blue", "rdp:red", FactionRelation.HOSTILE);
        assertTrue(matrix.areHostile("rdp:red", "rdp:blue"));

        matrix.setRelation("rdp:red", "rdp:blue", FactionRelation.ALLIED);
        assertEquals(FactionRelation.ALLIED, matrix.getRelation("rdp:blue", "rdp:red"));
        assertFalse(matrix.areHostile("rdp:blue", "rdp:red"));
    }

    @Test(expected = IllegalArgumentException.class)
    public void factionCannotBeHostileToItself() {
        new FactionRelationMatrix().setRelation("rdp:blue", "rdp:blue", FactionRelation.HOSTILE);
    }
}
