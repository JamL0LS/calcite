scoreboard objectives add hooks dummy
execute store result score #webs hooks run fill 194 -61 10 206 -57 18 minecraft:air replace minecraft:cobweb
execute if score #webs hooks matches 1.. run say woven
scoreboard objectives remove hooks
