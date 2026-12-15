use std::fs::File;
use std::io::{Read, Seek, SeekFrom};

const HEADER: u64 = 44;

pub fn read_wav(path: &str, start: u64, count: u64) -> std::io::Result<Vec<f32>> {
    let mut f = File::open(path)?;
    let total = f.metadata()?.len().saturating_sub(HEADER) / 2;
    let start = start.min(total);
    let count = count.min(total - start);
    f.seek(SeekFrom::Start(HEADER + start * 2))?;
    let mut bytes = vec![0u8; count as usize * 2];
    f.read_exact(&mut bytes)?;
    Ok(bytes.chunks_exact(2).map(|b| i16::from_le_bytes([b[0], b[1]]) as f32 / 32768.0).collect())
}

pub fn quietest_point(x: &[f32]) -> usize {
    const WIN: usize = 3200;
    const HOP: usize = 160;
    if x.len() <= WIN {
        return x.len() / 2;
    }
    (0..=x.len() - WIN)
        .step_by(HOP)
        .map(|i| (x[i..i + WIN].iter().map(|v| v * v).sum::<f32>(), i + WIN / 2))
        .min_by(|a, b| a.0.total_cmp(&b.0))
        .map_or(x.len() / 2, |(_, i)| i)
}

pub fn speech_only(x: &[f32]) -> Vec<f32> {
    const FRAME: usize = 480;
    const PAD: usize = 7;
    let n = x.len() / FRAME;
    if n == 0 {
        return Vec::new();
    }
    let db: Vec<f32> = x
        .chunks_exact(FRAME)
        .map(|c| 10.0 * (c.iter().map(|v| v * v).sum::<f32>() / FRAME as f32 + 1e-12).log10())
        .collect();
    let mut sorted = db.clone();
    sorted.sort_by(f32::total_cmp);
    let threshold = (sorted[n / 10] + 12.0).max(-55.0);
    let mut keep = vec![false; n];
    for (f, _) in db.iter().enumerate().filter(|(_, d)| **d > threshold) {
        keep[f.saturating_sub(PAD)..=(f + PAD).min(n - 1)].fill(true);
    }
    x.chunks_exact(FRAME).zip(keep).filter(|(_, k)| *k).flat_map(|(c, _)| c.iter().copied()).collect()
}

pub struct Resampler {
    up: u64,
    down: u64,
    half: i64,
    phases: u64,
    table: Vec<f32>,
    buf: Vec<f32>,
    buf_start: i64,
    next_out: u64,
    total_in: u64,
}

fn gcd(a: u64, b: u64) -> u64 {
    if b == 0 { a } else { gcd(b, a % b) }
}

impl Resampler {
    pub fn new(from: u32, to: u32) -> Resampler {
        let g = gcd(from as u64, to as u64);
        let (up, down) = (to as u64 / g, from as u64 / g);
        let cutoff = (to as f64 / from as f64).min(1.0) * 0.95;
        let half = (16.0 / cutoff).ceil() as i64;
        let taps = 2 * half as usize;
        let phases = up.min(1024);
        let mut table = vec![0f32; phases as usize * taps];
        for (ph, row) in table.chunks_exact_mut(taps).enumerate() {
            let frac = ph as f64 / phases as f64;
            let weights: Vec<f64> = (0..taps)
                .map(|j| {
                    let dist = (j as i64 - half + 1) as f64 - frac;
                    let t = std::f64::consts::PI * dist * cutoff;
                    let sinc = if t.abs() < 1e-9 { 1.0 } else { t.sin() / t };
                    let window = 0.5 + 0.5 * (std::f64::consts::PI * dist / half as f64).cos();
                    sinc * window.max(0.0)
                })
                .collect();
            let sum: f64 = weights.iter().sum();
            for (r, w) in row.iter_mut().zip(weights) {
                *r = (w / sum) as f32;
            }
        }
        Resampler { up, down, half, phases, table, buf: vec![0.0; half as usize], buf_start: -half, next_out: 0, total_in: 0 }
    }

    pub fn push(&mut self, x: &[f32]) -> Vec<f32> {
        if self.up == self.down {
            return x.to_vec();
        }
        self.total_in += x.len() as u64;
        self.buf.extend_from_slice(x);
        self.drain(u64::MAX)
    }

    pub fn finish(&mut self) -> Vec<f32> {
        if self.up == self.down {
            return Vec::new();
        }
        let limit = self.total_in * self.up / self.down;
        self.buf.resize(self.buf.len() + self.half as usize + 1, 0.0);
        self.drain(limit)
    }

    fn drain(&mut self, limit: u64) -> Vec<f32> {
        let taps = 2 * self.half as usize;
        let end = self.buf_start + self.buf.len() as i64;
        let mut out = Vec::new();
        while self.next_out < limit {
            let pos = self.next_out * self.down;
            let c = (pos / self.up) as i64;
            if c + self.half >= end {
                break;
            }
            let ph = ((pos % self.up) * self.phases / self.up) as usize;
            let i = (c - self.half + 1 - self.buf_start) as usize;
            let row = &self.table[ph * taps..(ph + 1) * taps];
            out.push(self.buf[i..i + taps].iter().zip(row).map(|(a, b)| a * b).sum());
            self.next_out += 1;
        }
        let keep = (self.next_out * self.down / self.up) as i64 - self.half + 1;
        let drop = (keep - self.buf_start).clamp(0, self.buf.len() as i64) as usize;
        self.buf.drain(..drop);
        self.buf_start += drop as i64;
        out
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn resample_keeps_tone_and_length() {
        for from in [8000, 22050, 44100, 48000] {
            let tone = |rate: u32, i: usize| (2.0 * std::f32::consts::PI * 440.0 * i as f32 / rate as f32).sin();
            let x: Vec<f32> = (0..from as usize).map(|i| tone(from, i)).collect();
            let mut r = Resampler::new(from, 16000);
            let mut y: Vec<f32> = x.chunks(777).flat_map(|c| r.push(c)).collect();
            y.extend(r.finish());
            assert!((y.len() as i64 - 16000).abs() <= 1, "{from}: {}", y.len());
            let err = (200..15800).map(|i| (y[i] - tone(16000, i)).abs()).fold(0.0, f32::max);
            assert!(err < 0.02, "{from}: {err}");
        }
    }
}
