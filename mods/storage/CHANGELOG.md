# Changelog

## 13.0.4

- Includes Assorted Bags 2.0.2, Assorted Containers 2.0.1 and Assorted Locks 2.0.3, so Inventory
  Essentials sorts bags, ender bags, lockers, item towers and the key ring. Sorting chests, barrels
  and shulker boxes with it needs Assorted Lib 5.0.6

## 13.0.3

- Includes Assorted Crates 2.0.3. Crates on a floor or ceiling face whoever places them, controllers
  put items in a crate that already holds them first, and a crate with items in it can't be broken
  instantly from the front

## 13.0.2

- Includes Assorted Crates 2.0.2 and Assorted Locks 2.0.2. Asking a crate what an extract would take no
  longer changes the item in the slot. Keys and the key ring can now be worn in a Curios belt slot, and
  the locksmith workbench shows a key's code and only takes a code once a key or lock is in

## 13.0.1

- Includes Assorted Bags 2.0.1, Assorted Crates 2.0.1 and Assorted Locks 2.0.1, so sorting mods such as
  ClientSort sort bags and ender bags, and leave crates and locks alone. A lock put in or taken out of
  an open ender bag switches its inventory straight away
- Requires Assorted Lib 5.0.2, which fixes sorting chests and bags without moving their locks

## 13.0.0

Updated to Minecraft 26.3, for NeoForge and Fabric.

- Added a Poplar warehouse crate, Poplar storage crates and a locked Poplar door
- Requires Assorted Lib 5.0.0

## 12.0.0

- Split into nine mods that can also be installed on their own. Assorted Chests, Assorted Barrels, Assorted Shulkers, Assorted Hoppers, Assorted Crates, Assorted Bags, Assorted Containers, Assorted Locks and Assorted Level Upgrades
- Assorted Storage still includes all of them
- Worlds from 11.x keep all your blocks, items, recipes and everything stored in them
- Each part can be turned off again in config/assortedstorage-parts.toml
- Each mod has its own config file now, so settings from assortedstorage-common.toml need setting again
- Requires Assorted Lib 4.3.0

## 11.1.1

- Added instruction manual support
- Requires Assorted Lib 4.1.0.

## 11.0.1

- Storage crates no longer lose everything past a stack when a hopper, pipe or funnel starts a
  transfer that does not go through.
- Storage crates report how much they really hold and don't stop at 64.
- Crate controllers list every slot of every crate they reach
- Taking from a crate hands back a proper stack of an item that does not stack to 64
- Locker doors close again instead of sticking open
- Requires Assorted Lib 4.0.1.

## 11.0.0

Updated to Minecraft 26.2, for NeoForge and Fabric.

- Cherry, pale oak and bamboo crates, warehouse crates and locked doors, plus a locked door for
  each of the eight copper doors.
- Crimson, warped and mangrove warehouse crates take any log of their wood.
- Requires Assorted Lib 4.0.0.
