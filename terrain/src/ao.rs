//! Soft shading in corners. Every corner of a face takes light and shade from the four blocks that touch it.
use crate::mesh::{View, WALK};
use crate::{Quad, State, BLOCKS_LIGHT, FULL_COLLISION, SOLID_RENDER};

const D: u8 = 0;
const U: u8 = 1;
const N: u8 = 2;
const S: u8 = 3;
const W: u8 = 4;
const E: u8 = 5;
const F: u8 = 6; // the other way around: 1 - value

/// The four neighbors of each side, and how much each of them counts for each corner when a face doesn't fill its block.
const SIDES: [[u8; 4]; 6] = [[W, E, N, S], [E, W, N, S], [U, D, E, W], [W, E, D, U], [U, D, N, S], [D, U, N, S]];
const WEIGHTS: [[[u8; 8]; 4]; 6] = [
    [[F + W, S, F + W, F + S, W, F + S, W, S], [F + W, N, F + W, F + N, W, F + N, W, N], [F + E, N, F + E, F + N, E, F + N, E, N], [F + E, S, F + E, F + S, E, F + S, E, S]],
    [[E, S, E, F + S, F + E, F + S, F + E, S], [E, N, E, F + N, F + E, F + N, F + E, N], [W, N, W, F + N, F + W, F + N, F + W, N], [W, S, W, F + S, F + W, F + S, F + W, S]],
    [[U, F + W, U, W, F + U, W, F + U, F + W], [U, F + E, U, E, F + U, E, F + U, F + E], [D, F + E, D, E, F + D, E, F + D, F + E], [D, F + W, D, W, F + D, W, F + D, F + W]],
    [[U, F + W, F + U, F + W, F + U, W, U, W], [D, F + W, F + D, F + W, F + D, W, D, W], [D, F + E, F + D, F + E, F + D, E, D, E], [U, F + E, F + U, F + E, F + U, E, U, E]],
    [[U, S, U, F + S, F + U, F + S, F + U, S], [U, N, U, F + N, F + U, F + N, F + U, N], [D, N, D, F + N, F + D, F + N, F + D, N], [D, S, D, F + S, F + D, F + S, F + D, S]],
    [[F + D, S, F + D, F + S, D, F + S, D, S], [F + D, N, F + D, F + N, D, F + N, D, N], [F + U, N, F + U, F + N, U, F + N, U, N], [F + U, S, F + U, F + S, U, F + S, U, S]],
];
const ORDER: [[usize; 4]; 6] = [[0, 1, 2, 3], [2, 3, 0, 1], [3, 0, 1, 2], [0, 1, 2, 3], [3, 0, 1, 2], [1, 2, 3, 0]];

#[derive(Default)]
pub struct Corners {
    pub bright: [f32; 4],
    pub light: [u32; 4],
}

/// Does a quad leave part of its block's side free, and does it lie against the next block (so that it takes its light from there)?
pub fn reach(q: &Quad, s: &State, sizes: Option<&mut [f32; 12]>) -> (bool, bool) {
    let (mut lo, mut hi) = ([32.0f32; 3], [-32.0f32; 3]);
    for p in &q.pos {
        for i in 0..3 {
            lo[i] = lo[i].min(p[i]);
            hi[i] = hi[i].max(p[i]);
        }
    }
    if let Some(z) = sizes {
        *z = [lo[1], hi[1], lo[2], hi[2], lo[0], hi[0], 1.0 - lo[1], 1.0 - hi[1], 1.0 - lo[2], 1.0 - hi[2], 1.0 - lo[0], 1.0 - hi[0]];
    }
    let free = |a: usize, b: usize| lo[a] >= 1.0E-4 || lo[b] >= 1.0E-4 || hi[a] <= 0.9999 || hi[b] <= 0.9999;
    let full = s.flags & FULL_COLLISION != 0;
    let (axis, up) = match q.dir {
        D => (1, false),
        U => (1, true),
        N => (2, false),
        S => (2, true),
        W => (0, false),
        _ => (0, true),
    };
    let part = match axis {
        0 => free(1, 2),
        1 => free(0, 2),
        _ => free(0, 1),
    };
    (part, lo[axis] == hi[axis] && (if up { hi[axis] > 0.9999 } else { lo[axis] < 1.0E-4 } || full))
}

fn mix(mut a: u32, mut b: u32, mut c: u32, d: u32) -> u32 {
    if a == 0 {
        a = d;
    }
    if b == 0 {
        b = d;
    }
    if c == 0 {
        c = d;
    }
    (a + b + c + d) >> 2 & 0xFF00FF
}

fn weigh(l: &[u32; 4], w: &[f32; 4]) -> u32 {
    let part = |s: u32| (0..4).map(|i| (l[i] >> s & 255) as f32 * w[i]).fold(0.0, |a, b| a + b) as i32 as u32 & 255;
    part(16) << 16 | part(0)
}

impl Corners {
    pub fn calculate(&mut self, v: &View, s: &State, here: usize, q: &Quad) {
        let mut sizes = [0.0; 12];
        let (part, next) = reach(q, s, Some(&mut sizes));
        let dir = q.dir as usize;
        let front = WALK[dir];
        let from = if next { here as isize + front } else { here as isize };
        let side: [isize; 4] = std::array::from_fn(|i| WALK[SIDES[dir][i] as usize]);
        let look = |i: isize| {
            let st = v.state(i as usize);
            (v.light_for(st, i as usize), st.shade)
        };
        let n: [(u32, f32); 4] = std::array::from_fn(|i| look(from + side[i]));
        let open: [bool; 4] = std::array::from_fn(|i| v.state((from + side[i] + front) as usize).flags & BLOCKS_LIGHT == 0);
        // the blocks across the corners count only when one can look past their neighbors
        let across = |a: usize, b: usize| if !open[b] && !open[a] { n[0] } else { look(from + side[a] + side[b]) };
        let (c02, c03, c12, c13) = (across(0, 2), across(0, 3), across(1, 2), across(1, 3));
        let ahead = v.state((here as isize + front) as usize);
        let own = if next || ahead.flags & SOLID_RENDER == 0 { v.light_for(ahead, (here as isize + front) as usize) } else { v.light_for(s, here) };
        let middle = v.state(from as usize).shade;
        let b = [(n[3].1 + n[0].1 + c03.1 + middle) * 0.25, (n[2].1 + n[0].1 + c02.1 + middle) * 0.25, (n[2].1 + n[1].1 + c12.1 + middle) * 0.25, (n[3].1 + n[1].1 + c13.1 + middle) * 0.25];
        let l = [mix(n[3].0, n[0].0, c03.0, own), mix(n[2].0, n[0].0, c02.0, own), mix(n[2].0, n[1].0, c12.0, own), mix(n[3].0, n[1].0, c13.0, own)];
        for i in 0..4 {
            let to = ORDER[dir][i];
            if part {
                let k = &WEIGHTS[dir][i];
                let w: [f32; 4] = std::array::from_fn(|j| sizes[k[j * 2] as usize] * sizes[k[j * 2 + 1] as usize]);
                self.bright[to] = b[0] * w[0] + b[1] * w[1] + b[2] * w[2] + b[3] * w[3];
                self.light[to] = weigh(&l, &w);
            } else {
                self.bright[to] = b[i];
                self.light[to] = l[i];
            }
        }
        let shade = v.shade(dir, q.shade);
        for x in self.bright.iter_mut() {
            *x *= shade;
        }
    }
}
