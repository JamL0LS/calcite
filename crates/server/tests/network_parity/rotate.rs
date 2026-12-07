pub const ROTATE_COMMANDS: &[&str] = &[
    "rotate @s 90 45",
    "rotate @s ~10 ~-5",
    "rotate @s ~ ~",
    "rotate @s ~400 ~100",
    "rotate @s facing 0 100 0",
    "rotate @s facing entity @s",
    "rotate @s facing entity @s eyes",
    "rotate Nobody 0 0",
    "execute rotated 30 20 run rotate @s ~ ~5",
    "execute anchored eyes run rotate @s facing 3 4 5",
    "rotate @s 0 0",
];
