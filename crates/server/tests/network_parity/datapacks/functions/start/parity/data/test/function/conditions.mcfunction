execute if function test:seven run say seven is truthy
execute unless function test:zero run say zero is falsy
execute if function test:fail run say never printed
execute unless function test:hello run say hello returns nothing
execute if function #test:group run say the group returned
execute if function #test:empty run say an empty tag runs nothing
execute store result storage test:out conditions int 1 if function test:seven
