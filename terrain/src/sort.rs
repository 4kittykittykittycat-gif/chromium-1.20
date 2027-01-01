//! See-through quads (water, stained glass, ice) are drawn from the far ones to the near ones.
use crate::{Key, World};

const SEE_THROUGH: usize = 3;
pub const QUAD: usize = 128;

fn sorted(data: &[u8], from: [f32; 3]) -> Vec<u8> {
    let f = |at: usize| f32::from_le_bytes([data[at], data[at + 1], data[at + 2], data[at + 3]]);
    let mut order: Vec<(f32, u32)> = (0..data.len() / QUAD)
        .map(|q| {
            let (a, b) = (q * QUAD, q * QUAD + 64); // the middle between two opposite corners
            let d = |i: usize| (f(a + i * 4) + f(b + i * 4)) / 2.0 - from[i];
            (d(0) * d(0) + d(1) * d(1) + d(2) * d(2), q as u32)
        })
        .collect();
    order.sort_by(|a, b| b.0.total_cmp(&a.0));
    let mut out = Vec::with_capacity(data.len());
    for (_, q) in order {
        out.extend_from_slice(&data[q as usize * QUAD..(q as usize + 1) * QUAD]);
    }
    out
}

pub fn keep(w: &mut World, key: Key, region: [f32; 3], camera: [f32; 3]) {
    if w.layers[SEE_THROUGH].is_empty() {
        w.see_through.remove(&key);
        return;
    }
    let s = sorted(&w.layers[SEE_THROUGH], [region[0] + camera[0], region[1] + camera[1], region[2] + camera[2]]);
    w.layers[SEE_THROUGH].clear();
    w.layers[SEE_THROUGH].extend_from_slice(&s);
    w.see_through.insert(key, (s, region));
}

pub fn again(w: &mut World, key: Key, camera: [f32; 3]) -> bool {
    let Some((data, region)) = w.see_through.get(&key) else { return false };
    let s = sorted(data, [region[0] + camera[0], region[1] + camera[1], region[2] + camera[2]]);
    w.layers[SEE_THROUGH].extend_from_slice(&s);
    true
}
