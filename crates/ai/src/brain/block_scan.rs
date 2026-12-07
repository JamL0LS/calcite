pub struct ManhattanBox {
    origin: [i32; 3],
    reach: [i32; 3],
    max_depth: i32,
    depth: i32,
    max_x: i32,
    max_y: i32,
    x: i32,
    y: i32,
    mirror: Option<[i32; 3]>,
}

impl ManhattanBox {
    pub fn new(origin: [i32; 3], reach_x: i32, reach_y: i32, reach_z: i32) -> ManhattanBox {
        ManhattanBox {
            origin,
            reach: [reach_x, reach_y, reach_z],
            max_depth: reach_x + reach_y + reach_z,
            depth: 0,
            max_x: 0,
            max_y: 0,
            x: 0,
            y: 0,
            mirror: None,
        }
    }
}

impl Iterator for ManhattanBox {
    type Item = [i32; 3];

    fn next(&mut self) -> Option<[i32; 3]> {
        if let Some(mirrored) = self.mirror.take() {
            return Some(mirrored);
        }
        let [reach_x, reach_y, reach_z] = self.reach;
        let [origin_x, origin_y, origin_z] = self.origin;
        loop {
            if self.y > self.max_y {
                self.x += 1;
                if self.x > self.max_x {
                    self.depth += 1;
                    if self.depth > self.max_depth {
                        return None;
                    }
                    self.max_x = reach_x.min(self.depth);
                    self.x = -self.max_x;
                }
                self.max_y = reach_y.min(self.depth - self.x.abs());
                self.y = -self.max_y;
            }
            let (x, y) = (self.x, self.y);
            self.y += 1;
            let z = self.depth - x.abs() - y.abs();
            if z <= reach_z {
                if z != 0 {
                    self.mirror = Some([origin_x + x, origin_y + y, origin_z - z]);
                }
                return Some([origin_x + x, origin_y + y, origin_z + z]);
            }
        }
    }
}
