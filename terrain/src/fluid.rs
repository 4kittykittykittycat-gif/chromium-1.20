//! Water and lava.
use crate::mesh::{put, Vertex, View, WALK};
use crate::{State, MOVES_NOT, OCCLUDES, OVERLAY, SOLID, SOLID_RENDER};

const UP: isize = WALK[1];
const DOWN: isize = WALK[0];
const NORTH: isize = WALK[2];
const SOUTH: isize = WALK[3];
const WEST: isize = WALK[4];
const EAST: isize = WALK[5];

fn step(i: usize, d: isize) -> usize {
    (i as isize + d) as usize
}

fn full(v: &View, s: &State, side: usize, up_to: f32) -> bool {
    if s.flags & OCCLUDES == 0 {
        return false;
    }
    let Some(m) = v.masks.get(s.faces[side] as usize) else { return false };
    (0..16).all(|row| row as f32 / 16.0 >= up_to || m[row] == 0xFFFF)
}

fn height(v: &View, kind: u8, i: usize) -> f32 {
    let s = v.state(i);
    if s.fluid == kind {
        if v.state(step(i, UP)).fluid == kind {
            1.0
        } else {
            s.fluid_height
        }
    } else if s.flags & SOLID == 0 {
        0.0
    } else {
        -1.0
    }
}

fn average(v: &View, kind: u8, own: f32, a: f32, b: f32, corner: usize) -> f32 {
    if a >= 1.0 || b >= 1.0 {
        return 1.0;
    }
    let (mut sum, mut n) = (0.0f32, 0.0f32);
    let mut add = |h: f32| {
        if h >= 0.8 {
            sum += h * 10.0;
            n += 10.0;
        } else if h >= 0.0 {
            sum += h;
            n += 1.0;
        }
    };
    if b > 0.0 || a > 0.0 {
        let h = height(v, kind, corner);
        if h >= 1.0 {
            return 1.0;
        }
        add(h);
    }
    add(own);
    add(b);
    add(a);
    sum / n
}

/// 1.17 and earlier: each corner from the four blocks around it.
fn old_corner(v: &View, kind: u8, i: usize) -> f32 {
    let (mut sum, mut n) = (0.0f32, 0i32);
    for j in 0..4 {
        let at = step(i, if j & 1 != 0 { WEST } else { 0 } + if j >> 1 & 1 != 0 { NORTH } else { 0 });
        if v.state(step(at, UP)).fluid == kind {
            return 1.0;
        }
        let s = v.state(at);
        if s.fluid == kind {
            if s.fluid_height >= 0.8 {
                sum += s.fluid_height * 10.0;
                n += 10;
            } else {
                sum += s.fluid_height;
                n += 1;
            }
        } else if s.flags & SOLID == 0 {
            n += 1;
        }
    }
    sum / n as f32
}

fn flow(v: &View, s: &State, here: usize) -> (f64, f64) {
    let (mut x, mut z) = (0.0f64, 0.0f64);
    for (d, sx, sz) in [(NORTH, 0.0, -1.0), (EAST, 1.0, 0.0), (SOUTH, 0.0, 1.0), (WEST, -1.0, 0.0)] {
        let i = step(here, d);
        let o = v.state(i);
        if o.fluid != 0 && o.fluid != s.fluid {
            continue;
        }
        let mut f = 0.0f32;
        if o.fluid == 0 {
            if o.flags & MOVES_NOT == 0 {
                let below = v.state(step(i, DOWN));
                if below.fluid == s.fluid && below.fluid_height > 0.0 {
                    f = s.fluid_height - (below.fluid_height - 0.8888889);
                }
            }
        } else {
            f = s.fluid_height - o.fluid_height;
        }
        x += sx * f as f64;
        z += sz * f as f64;
    }
    (x, z)
}

fn lerp(t: f32, a: f32, b: f32) -> f32 {
    a + t * (b - a)
}

pub fn build(v: &View, s: &State, here: usize, at: [f32; 3], tint: [f32; 3], out: &mut Vec<u8>) {
    let kind = s.fluid;
    let pic = if kind == 2 { [3, 4] } else { [0, 1] };
    let (still, moving, overlay) = (v.sprites[pic[0]], v.sprites[pic[1]], v.sprites[2]);
    let next: [usize; 6] = std::array::from_fn(|d| step(here, WALK[d]));
    let side = |d: usize| (v.old_water || v.baked || !full(v, s, d, 1.0)) && v.state(next[d]).fluid != kind;
    let top = v.state(next[1]).fluid != kind;
    let bottom = side(0) && !full(v, v.state(next[0]), 1, 1.0);
    let sides = [side(2), side(3), side(4), side(5)];
    if !top && !bottom && !sides.contains(&true) {
        return;
    }
    let light_at = |i: usize| {
        let (a, b) = (v.light(i), v.light(step(i, UP)));
        (a & 255).max(b & 255) | (a >> 16 & 255).max(b >> 16 & 255) << 16
    };
    let (mut ne, mut nw, mut se, mut sw);
    if v.old_water {
        nw = old_corner(v, kind, here);
        sw = old_corner(v, kind, next[3]);
        se = old_corner(v, kind, step(next[5], SOUTH));
        ne = old_corner(v, kind, next[5]);
    } else {
        let own = height(v, kind, here);
        if own >= 1.0 {
            (ne, nw, se, sw) = (1.0, 1.0, 1.0, 1.0);
        } else {
            let (n, so, e, w) = (height(v, kind, next[2]), height(v, kind, next[3]), height(v, kind, next[5]), height(v, kind, next[4]));
            ne = average(v, kind, own, n, e, step(here, NORTH + EAST));
            nw = average(v, kind, own, n, w, step(here, NORTH + WEST));
            se = average(v, kind, own, so, e, step(here, SOUTH + EAST));
            sw = average(v, kind, own, so, w, step(here, SOUTH + WEST));
        }
    }
    let [x, y, z] = at;
    let low = if bottom && !v.old_water { 0.001 } else { 0.0 };
    // 1.14's and 1.15's pieces of a model have their shade in their color already, so the table of shades is all 1 there
    let (up, down, ns, we) = if v.bare_hides || v.baked { (1.0, 0.5, 0.8, 0.6) } else { (v.shades[1], v.shades[0], v.shades[2], v.shades[4]) };
    let mut vertex = |px: f32, py: f32, pz: f32, k: f32, u: f32, t: f32, light: u32| {
        put(out, &Vertex { pos: [px, py, pz], color: [(k * tint[0] * 255.0) as i32 as u8, (k * tint[1] * 255.0) as i32 as u8, (k * tint[2] * 255.0) as i32 as u8, 255], uv: [u, t], light, normal: [0, 127, 0] })
    };
    if top && !(nw.min(sw).min(se.min(ne)) >= 1.0 && full(v, v.state(next[1]), 0, 1.0)) {
        nw -= 0.001;
        sw -= 0.001;
        se -= 0.001;
        ne -= 0.001;
        let (fx, fz) = flow(v, s, here);
        let (mut u, mut t);
        if fx == 0.0 && fz == 0.0 {
            let [u0, u1, v0, v1, _] = still;
            u = [u0, u0, u1, u1];
            t = [v0, v1, v1, v0];
        } else {
            let [u0, u1, v0, v1, _] = moving;
            let a = fz.atan2(fx) as f32 - std::f32::consts::FRAC_PI_2;
            let (sn, cs) = (a.sin() * 0.25, a.cos() * 0.25);
            let (gu, gv) = (|k: f32| u0 + (u1 - u0) * k, |k: f32| v0 + (v1 - v0) * k);
            u = [gu(0.5 + (-cs - sn)), gu(0.5 + (-cs + sn)), gu(0.5 + (cs + sn)), gu(0.5 + (cs - sn))];
            t = [gv(0.5 + (-cs + sn)), gv(0.5 + (cs + sn)), gv(0.5 + (cs - sn)), gv(0.5 + (-cs - sn))];
        }
        let (mu, mt) = ((u[0] + u[1] + u[2] + u[3]) / 4.0, (t[0] + t[1] + t[2] + t[3]) / 4.0);
        for i in 0..4 {
            u[i] = lerp(still[4], u[i], mu);
            t[i] = lerp(still[4], t[i], mt);
        }
        let l = light_at(here);
        let c = [(x, y + nw, z), (x, y + sw, z + 1.0), (x + 1.0, y + se, z + 1.0), (x + 1.0, y + ne, z)];
        for i in 0..4 {
            vertex(c[i].0, c[i].1, c[i].2, up, u[i], t[i], l);
        }
        // seen from below as well, when there is room above
        let above = next[1];
        let room = (-1..=1).any(|a| (-1..=1).any(|b| {
            let o = v.state(step(above, a * EAST + b * SOUTH));
            o.fluid != kind && o.flags & SOLID_RENDER == 0
        }));
        if room {
            for i in [0, 3, 2, 1] {
                vertex(c[i].0, c[i].1, c[i].2, up, u[i], t[i], l);
            }
        }
    }
    if bottom {
        let [u0, u1, v0, v1, _] = still;
        let (l, k) = (light_at(next[0]), down);
        vertex(x, y + low, z + 1.0, k, u0, v1, l);
        vertex(x, y + low, z, k, u0, v0, l);
        vertex(x + 1.0, y + low, z, k, u1, v0, l);
        vertex(x + 1.0, y + low, z + 1.0, k, u1, v1, l);
    }
    let l = light_at(here);
    // in the game's order: north, east, south, west
    for (d, show, a, b, x0, x1, z0, z1) in [
        (2, sides[0], nw, ne, x, x + 1.0, z + 0.001, z + 0.001),
        (5, sides[3], ne, se, x + 1.0 - 0.001, x + 1.0 - 0.001, z, z + 1.0),
        (3, sides[1], se, sw, x + 1.0, x, z + 1.0 - 0.001, z + 1.0 - 0.001),
        (4, sides[2], sw, nw, x + 0.001, x + 0.001, z + 1.0, z),
    ] {
        let o = v.state(next[d]);
        if !show || full(v, o, crate::mesh::OPPOSITE[d], a.max(b)) {
            continue;
        }
        let glass = kind == 1 && o.flags & OVERLAY != 0;
        let [u0, u1, v0, v1, _] = if glass { overlay } else { moving };
        let (half, gv) = (u0 + (u1 - u0) * 0.5, |k: f32| v0 + (v1 - v0) * k);
        let (ta, tb, tm) = (gv((1.0 - a) * 0.5), gv((1.0 - b) * 0.5), gv(0.5));
        let k = up * if d < 4 { ns } else { we };
        let l = if v.bare_hides { light_at(next[d]) } else { l };
        let c = [(x0, y + a, z0, u0, ta), (x1, y + b, z1, half, tb), (x1, y + low, z1, half, tm), (x0, y + low, z0, u0, tm)];
        for i in 0..4 {
            vertex(c[i].0, c[i].1, c[i].2, k, c[i].3, c[i].4, l);
        }
        if !glass {
            for i in [3, 2, 1, 0] {
                vertex(c[i].0, c[i].1, c[i].2, k, c[i].3, c[i].4, l);
            }
        }
    }
}
