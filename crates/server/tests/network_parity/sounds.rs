pub const SOUND_COMMANDS: &[&str] = &[
    "playsound minecraft:entity.player.levelup",
    "playsound minecraft:custom.sound player @s",
    "playsound minecraft:entity.player.levelup ambient @a ~ ~ ~ 2 0.5",
    "playsound minecraft:entity.player.levelup hostile @s ~100 ~ ~ 1 1",
    "playsound minecraft:entity.player.levelup hostile @s ~100 ~ ~ 1 1 0.5",
    "playsound minecraft:entity.player.levelup neutral @s ~20 ~ ~ 1.5",
    "playsound minecraft:entity.player.levelup voice @s ~ ~ ~ -1",
    "playsound minecraft:entity.player.levelup ui @s ~ ~ ~ 1 3",
    "playsound minecraft:entity.player.levelup music Nobody",
    "playsound Bad",
    "stopsound @s",
    "stopsound @s * minecraft:entity.player.levelup",
    "stopsound @s weather",
    "stopsound @s block minecraft:block.stone.break",
    "stopsound @a master",
    "stopsound Nobody",
];

pub const SOUND_SUGGESTIONS: &[&str] = &[
    "playsound minecraft:entity.player.lev",
    "playsound minecraft:entity.player.levelup ",
    "stopsound @s ",
    "stopsound @s * minecraft:block.anvil.l",
    "stopsound @s record ui.toast.in",
];
