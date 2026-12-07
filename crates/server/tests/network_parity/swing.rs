pub const SWING_COMMANDS: &[&str] = &[
    "swing @s mainhand bogus",
    "swing @s mainhand stab 0",
    "swing @s offhand stab 0.4",
    "swing @s offhand stab 2x",
    "swing Nobody",
    "swing @s mainhand none 1",
    "swing @s offhand stab 1",
    "swing @a mainhand whack 0.6",
    "swing @s offhand stab 1t",
    "execute as @s run swing @s offhand none 1",
    "swing",
    "swing @s mainhand whack 1000",
    "swing",
];

pub const SWING_SUGGESTIONS: &[&str] = &["swing @s mainhand ", "swing @s offhand s", "swing @s "];
