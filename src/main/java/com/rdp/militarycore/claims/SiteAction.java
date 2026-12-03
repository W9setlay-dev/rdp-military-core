package com.rdp.militarycore.claims;

/** Site action identifiers; mining and ordinary block use remain native and are never claim-enforced. */
public enum SiteAction {
    BREAK_BLOCK, PLACE_BLOCK, EXTRACT_RESOURCE, USE_BLOCK, USE_TILE, OPEN_CONTAINER, TRANSFER_ITEMS,
    USE_VEHICLE, USE_NETWORK, USE_NPC, TRIGGER_OBJECTIVE, ENTER_SITE, REPAIR, DAMAGE_ASSET
}
