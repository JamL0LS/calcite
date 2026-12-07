use calcite_random::RandomSource;

use crate::mth::floor;
use crate::noise::gradient::{GRADIENT, GradientNoise};

#[derive(Clone, Debug)]
pub struct SimplexNoise {
    noise: GradientNoise,
    f2: f64,
    g2: f64,
}

impl SimplexNoise {
    pub fn without_offset(random: &mut impl RandomSource) -> SimplexNoise {
        let sqrt_3 = 3.0f64.sqrt();
        SimplexNoise {
            noise: GradientNoise::with_offset_scale(random, 0.0),
            f2: 0.5 * (sqrt_3 - 1.0),
            g2: (3.0 - sqrt_3) / 6.0,
        }
    }

    pub fn get_2d(&self, x: f64, y: f64) -> f32 {
        let (f2, g2) = (self.f2, self.g2);
        let x_in = x + self.noise.offset_x;
        let y_in = y + self.noise.offset_y;
        let s = (x_in + y_in) * f2;
        let i = floor(x_in + s);
        let j = floor(y_in + s);
        let t = f64::from(i.wrapping_add(j)) * g2;
        let x0 = x_in - (f64::from(i) - t);
        let y0 = y_in - (f64::from(j) - t);
        let (i1, j1) = if x0 > y0 { (1, 0) } else { (0, 1) };
        let x1 = x0 - f64::from(i1) + g2;
        let y1 = y0 - f64::from(j1) + g2;
        let x2 = x0 - 1.0 + 2.0 * g2;
        let y2 = y0 - 1.0 + 2.0 * g2;
        let ii = i & 0xFF;
        let jj = j & 0xFF;
        let permute = |value: i32| self.noise.permute(value);
        let gi0 = permute(ii + permute(jj)) % 12;
        let gi1 = permute(ii + i1 + permute(jj + j1)) % 12;
        let gi2 = permute(ii + 1 + permute(jj + 1)) % 12;
        let n0 = corner(gi0, x0, y0);
        let n1 = corner(gi1, x1, y1);
        let n2 = corner(gi2, x2, y2);
        (70.0 * (n0 + n1 + n2)) as f32
    }
}

fn corner(index: i32, x: f64, y: f64) -> f64 {
    let z = 0.0f64;
    let mut t = 0.5 - x * x - y * y - z * z;
    if t < 0.0 {
        return 0.0;
    }
    t *= t;
    let [gx, gy, gz] = GRADIENT[index as usize];
    t * t * (f64::from(gx) * x + f64::from(gy) * y + f64::from(gz) * z)
}
