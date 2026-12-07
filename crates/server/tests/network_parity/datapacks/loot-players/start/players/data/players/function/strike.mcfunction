difficulty peaceful
summon lightning_bolt 30 -50 30
execute if entity @e[type=lightning_bolt,predicate=players:bolt] run say quiet bolt
schedule function players:struck 1t
