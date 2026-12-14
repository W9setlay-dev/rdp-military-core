package com.rdp.militarycore.warfare;

import com.rdp.militarycore.persistence.ValidatedSavedData;
import net.minecraft.nbt.*;
import net.minecraft.world.storage.*;
import org.junit.*;
import org.junit.rules.TemporaryFolder;
import java.io.*;
import java.lang.reflect.Proxy;
import static org.junit.Assert.*;

public class ValidatedSavedDataTest {
    @Rule public TemporaryFolder directory = new TemporaryFolder();
    private MapStorage storage() {
        ISaveHandler handler = (ISaveHandler)Proxy.newProxyInstance(ISaveHandler.class.getClassLoader(), new Class<?>[]{ISaveHandler.class},
                (proxy, method, arguments) -> method.getName().equals("getMapFileFromName") ? new File(directory.getRoot(), arguments[0] + ".dat") : null);
        return new MapStorage(handler);
    }
    @Test public void mapStorageCannotTurnUnsupportedSchemaIntoAnEmptyWritableLedger() throws Exception {
        NBTTagCompound root = new NBTTagCompound(), invalid = new NBTTagCompound(); invalid.setInteger("Version", 99); root.setTag("data", invalid);
        try (FileOutputStream output = new FileOutputStream(new File(directory.getRoot(), "broken.dat"))) { CompressedStreamTools.writeCompressed(root, output); }
        MapStorage storage = storage();
        PersonnelSavedData data = (PersonnelSavedData)storage.getOrLoadData(PersonnelSavedData.class, "broken");
        assertNotNull(data); assertSame(data, storage.getOrLoadData(PersonnelSavedData.class, "broken"));
        assertThrows(ValidatedSavedData.Unavailable.class, data::requireReadable);
        assertThrows(ValidatedSavedData.Unavailable.class, () -> data.writeToNBT(new NBTTagCompound()));
        assertFalse(data.isDirty());
    }
    @Test public void compressedReadFailureIsAlsoHeldBeforeAnyOwnerMutation() throws Exception {
        try (FileOutputStream output = new FileOutputStream(new File(directory.getRoot(), "broken.dat"))) { output.write(new byte[]{1, 2, 3, 4}); }
        PersonnelSavedData data = (PersonnelSavedData)storage().getOrLoadData(PersonnelSavedData.class, "broken");
        assertNotNull(data); assertThrows(ValidatedSavedData.Unavailable.class, data::requireReadable); assertFalse(data.isDirty());
    }
}
