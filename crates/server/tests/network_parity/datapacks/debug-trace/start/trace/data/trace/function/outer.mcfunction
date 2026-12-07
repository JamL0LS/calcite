say outer
scoreboard objectives add traced dummy
scoreboard players set @s traced 3
function trace:inner
execute as @s run function trace:inner
tellraw @s "told"
scoreboard players get Nobody traced
return 5
say unreachable
