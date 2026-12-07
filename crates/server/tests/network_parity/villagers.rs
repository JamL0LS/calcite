use std::net::SocketAddr;
use std::time::Duration;

use super::farm::{alone, commands};
use super::party::{Party, compare_parties};

const SETTLE: Duration = Duration::from_millis(1500);
const VILLAGERS: &[&str] = &[
    "summon villager ~3 ~ ~ {NoAI:1b,Silent:1b}",
    r#"summon villager ~3 ~ ~2 {NoAI:1b,VillagerData:{type:"minecraft:taiga",profession:"minecraft:librarian",level:3},Xp:80,FoodLevel:5b,RestocksToday:1,LastRestock:40L}"#,
    r#"summon villager ~4 ~ ~-2 {NoAI:1b,Age:-24000,VillagerData:{profession:"minecraft:farmer"},Gossips:[{Target:[I;1,2,3,4],Type:"trading",Value:10},{Target:[I;9,8,7,6],Type:"major_positive",Value:3},{Target:[I;5,6,7,8],Type:"nosuch",Value:9}]}"#,
    r#"summon villager ~2 ~ ~-3 {NoAI:1b,VillagerDataFinalized:1b,Inventory:[{id:"minecraft:bread",count:3},{id:"minecraft:wheat_seeds",count:12}],Offers:{Recipes:[{buy:{id:"minecraft:emerald",count:3},sell:{id:"minecraft:bread",count:6},maxUses:16,xp:2,priceMultiplier:0.05f}]}}"#,
    r#"summon villager ~-3 ~ ~2 {NoAI:1b,Brain:{memories:{"minecraft:last_slept":{value:100L},"minecraft:home":{value:{dimension:"minecraft:overworld",pos:[I;1,2,3]}},"minecraft:golem_detected_recently":{value:1b,ttl:200L},"minecraft:play_dead_ticks":{value:5},"minecraft:last_worked_at_poi":{value:7L},"minecraft:item_pickup_cooldown_ticks":{value:9,ttl:30L}}},VillagerData:{type:"minecraft:nosuch",level:0}}"#,
];
const HURT: &[&str] = &["damage @e[type=villager,limit=1,sort=nearest] 1 minecraft:magic"];

pub fn compare(vanilla: SocketAddr, ours: SocketAddr) -> Vec<String> {
    compare_parties((vanilla, None), (ours, None), "villagers", village)
}

fn village(party: &mut Party<'_>) {
    alone(party);
    commands(party, VILLAGERS, SETTLE);
    commands(party, HURT, SETTLE);
}
