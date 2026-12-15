mod audio;

use std::panic::{AssertUnwindSafe, catch_unwind};
use std::sync::Arc;

use jni::JNIEnv;
use jni::objects::{JByteArray, JFloatArray, JObject, JString};
use jni::sys::{jboolean, jfloatArray, jint, jlong, jstring};
use tinyasr::{Event, Files, Models, Options, Session, Transcription, Word};

struct Live {
    session: Session<'static>,
    _models: Arc<Models>,
}

struct Job {
    transcription: Transcription<'static>,
    _models: Arc<Models>,
}

type Result<T> = std::result::Result<T, String>;

fn err(e: impl std::fmt::Display) -> String {
    e.to_string()
}

fn guard<T>(env: &mut JNIEnv, fallback: T, f: impl FnOnce(&mut JNIEnv) -> Result<T>) -> T {
    let message = match catch_unwind(AssertUnwindSafe(|| f(&mut *env))) {
        Ok(Ok(value)) => return value,
        Ok(Err(e)) => e,
        Err(panic) => panic
            .downcast_ref::<&str>()
            .map(|s| s.to_string())
            .or_else(|| panic.downcast_ref::<String>().cloned())
            .unwrap_or_else(|| "native panic".into()),
    };
    if !env.exception_check().unwrap_or(true) {
        let _ = env.throw_new("java/lang/RuntimeException", message);
    }
    fallback
}

fn to_handle<T>(value: T) -> jlong {
    Box::into_raw(Box::new(value)) as jlong
}

fn handle<'a, T>(h: jlong) -> Result<&'a mut T> {
    // SAFETY: non-zero handles come from `to_handle::<T>` and Kotlin clears them on close.
    unsafe { (h as *mut T).as_mut() }.ok_or_else(|| "closed handle".into())
}

fn release<T>(h: jlong) {
    if h != 0 {
        // SAFETY: see `handle`; each handle is released once.
        drop(unsafe { Box::from_raw(h as *mut T) });
    }
}

/// SAFETY: the returned reference must not outlive `models`, which the caller stores next to it
/// and drops after it.
unsafe fn extend(models: &Arc<Models>) -> &'static Models {
    unsafe { &*Arc::as_ptr(models) }
}

fn string(env: &mut JNIEnv, s: &JString) -> Result<String> {
    Ok(env.get_string(s).map_err(err)?.into())
}

fn jstr(env: &mut JNIEnv, s: &str) -> Result<jstring> {
    Ok(env.new_string(s).map_err(err)?.into_raw())
}

fn bytes(env: &mut JNIEnv, a: &JByteArray) -> Result<Vec<u8>> {
    env.convert_byte_array(a).map_err(err)
}

fn floats(env: &mut JNIEnv, a: &JFloatArray, len: jint) -> Result<Vec<f32>> {
    let mut buf = vec![0.0; len.max(0) as usize];
    env.get_float_array_region(a, 0, &mut buf).map_err(err)?;
    Ok(buf)
}

fn jfloats(env: &mut JNIEnv, x: &[f32]) -> Result<jfloatArray> {
    let a = env.new_float_array(x.len() as jint).map_err(err)?;
    env.set_float_array_region(&a, 0, x).map_err(err)?;
    Ok(a.into_raw())
}

fn split(list: &str) -> Vec<&str> {
    list.split(',').map(str::trim).filter(|c| !c.is_empty()).collect()
}

fn json_str(s: &str, o: &mut String) {
    o.push('"');
    for c in s.chars() {
        match c {
            '"' => o.push_str("\\\""),
            '\\' => o.push_str("\\\\"),
            '\n' => o.push_str("\\n"),
            c if (c as u32) < 0x20 => o.push_str(&format!("\\u{:04x}", c as u32)),
            c => o.push(c),
        }
    }
    o.push('"');
}

fn json_words(words: &[Word], o: &mut String) {
    o.push('[');
    for (i, w) in words.iter().enumerate() {
        if i > 0 {
            o.push(',');
        }
        o.push('[');
        json_str(&w.text, o);
        o.push_str(&format!(",{:.2},{:.2},{}]", w.start, w.end, w.join as u8));
    }
    o.push(']');
}

fn json_events(events: &[Event]) -> Option<String> {
    let mut items = Vec::new();
    for event in events {
        let mut o = String::new();
        match event {
            Event::Commit(words) => {
                o.push_str("{\"c\":");
                json_words(words, &mut o);
            }
            Event::Replace(words) => {
                o.push_str("{\"r\":");
                json_words(words, &mut o);
            }
            Event::Partial { open, tail } => {
                o.push_str("{\"o\":");
                json_words(open, &mut o);
                o.push_str(",\"t\":");
                json_words(tail, &mut o);
            }
            Event::Language(code) => {
                o.push_str("{\"l\":");
                json_str(code, &mut o);
            }
            Event::Eou { .. } => continue,
        }
        o.push('}');
        items.push(o);
    }
    (!items.is_empty()).then(|| format!("[{}]", items.join(",")))
}

fn events(env: &mut JNIEnv, ev: &[Event]) -> Result<jstring> {
    match json_events(ev) {
        Some(json) => jstr(env, &json),
        None => Ok(std::ptr::null_mut()),
    }
}

#[cfg(any(target_os = "android", target_os = "linux"))]
fn pin_to_big_cores() -> usize {
    let read = |cpu: usize, file: &str| -> Option<u64> {
        std::fs::read_to_string(format!("/sys/devices/system/cpu/cpu{cpu}/{file}")).ok()?.trim().parse().ok()
    };
    let speeds = |file: &str| -> Vec<u64> { (0..libc::CPU_SETSIZE as usize).map_while(|c| read(c, file)).collect() };
    let mut speed = speeds("cpu_capacity");
    if speed.is_empty() {
        speed = speeds("cpufreq/cpuinfo_max_freq");
    }
    let max = speed.iter().copied().max().unwrap_or(0);
    let big: Vec<usize> = (0..speed.len()).filter(|&i| max > 0 && speed[i] * 10 >= max * 9).collect();
    if big.is_empty() || big.len() == speed.len() {
        return big.len();
    }
    // SAFETY: cpu_set_t is plain data and only indices below CPU_SETSIZE are set.
    unsafe {
        let mut set: libc::cpu_set_t = std::mem::zeroed();
        big.iter().for_each(|&i| libc::CPU_SET(i, &mut set));
        libc::sched_setaffinity(0, std::mem::size_of::<libc::cpu_set_t>(), &set);
    }
    big.len()
}

fn threads_for(big: usize) -> usize {
    let available = std::thread::available_parallelism().map_or(1, |n| n.get());
    if big == 0 { available.min(2) } else { big.min(available).min(4) }
}

fn has_dot_product() -> bool {
    #[cfg(target_arch = "aarch64")]
    return std::arch::is_aarch64_feature_detected!("dotprod");
    #[cfg(not(target_arch = "aarch64"))]
    true
}

macro_rules! jni_fn {
    (fn $name:ident($env:ident $(, $arg:ident: $ty:ty)*) -> $ret:ty, $fallback:expr, $body:block) => {
        #[unsafe(no_mangle)]
        pub extern "system" fn $name<'l>(mut env: JNIEnv<'l>, _this: JObject<'l> $(, $arg: $ty)*) -> $ret {
            guard(&mut env, $fallback, |$env| $body)
        }
    };
}

jni_fn!(fn Java_uz_gapir_engine_Native_prepareThread(_env) -> jint, 1, {
    #[cfg(any(target_os = "android", target_os = "linux"))]
    let big = pin_to_big_cores();
    #[cfg(not(any(target_os = "android", target_os = "linux")))]
    let big = 0;
    Ok(threads_for(big) as jint)
});

jni_fn!(fn Java_uz_gapir_engine_Native_hasDotProduct(_env) -> jboolean, 0, {
    Ok(has_dot_product() as jboolean)
});

jni_fn!(fn Java_uz_gapir_engine_Native_modelLoad(env, asr: JByteArray<'l>, vad: JByteArray<'l>, para: JByteArray<'l>, threads: jint) -> jlong, 0, {
    let asr = bytes(env, &asr)?;
    let vad = bytes(env, &vad)?;
    let mut models = Models::load(Files { asr: &asr, vad: &vad }).map_err(err)?;
    if !para.is_null() {
        let para = bytes(env, &para)?;
        models.set_para(Some(&para)).map_err(err)?;
    }
    models.set_threads(threads.max(1) as usize);
    Ok(to_handle(Arc::new(models)))
});

jni_fn!(fn Java_uz_gapir_engine_Native_modelFree(_env, model: jlong) -> (), (), {
    release::<Arc<Models>>(model);
    Ok(())
});

jni_fn!(fn Java_uz_gapir_engine_Native_sessionNew(env, model: jlong, languages: JString<'l>, start: JString<'l>, beam: jint, low_cpu: jboolean) -> jlong, 0, {
    let models = handle::<Arc<Models>>(model)?.clone();
    let languages = string(env, &languages)?;
    let options = Options { start_lang: string(env, &start)?, beam: beam.max(1) as usize, low_cpu: low_cpu != 0, ..Default::default() };
    // SAFETY: `_models` keeps the models alive and is dropped after `session`.
    let session = Session::new(unsafe { extend(&models) }, &split(&languages), options);
    Ok(to_handle(Live { session, _models: models }))
});

jni_fn!(fn Java_uz_gapir_engine_Native_sessionPush(env, session: jlong, pcm: JFloatArray<'l>, len: jint) -> jstring, std::ptr::null_mut(), {
    let pcm = floats(env, &pcm, len)?;
    let ev = handle::<Live>(session)?.session.push(&pcm);
    events(env, &ev)
});

jni_fn!(fn Java_uz_gapir_engine_Native_sessionFinish(env, session: jlong) -> jstring, std::ptr::null_mut(), {
    let ev = handle::<Live>(session)?.session.finish();
    events(env, &ev)
});

jni_fn!(fn Java_uz_gapir_engine_Native_sessionLanguage(env, session: jlong) -> jstring, std::ptr::null_mut(), {
    let code = handle::<Live>(session)?.session.lang().to_string();
    jstr(env, &code)
});

jni_fn!(fn Java_uz_gapir_engine_Native_sessionFree(_env, session: jlong) -> (), (), {
    release::<Live>(session);
    Ok(())
});

jni_fn!(fn Java_uz_gapir_engine_Native_fileNew(env, model: jlong, path: JString<'l>, start: jlong, count: jlong, languages: JString<'l>, beam: jint) -> jlong, 0, {
    let models = handle::<Arc<Models>>(model)?.clone();
    let audio = audio::read_wav(&string(env, &path)?, start.max(0) as u64, count.max(0) as u64).map_err(err)?;
    let languages = string(env, &languages)?;
    // SAFETY: `_models` keeps the models alive and is dropped after `transcription`.
    let transcription = Transcription::new(unsafe { extend(&models) }, &audio, &split(&languages), beam.max(1) as usize);
    Ok(to_handle(Job { transcription, _models: models }))
});

jni_fn!(fn Java_uz_gapir_engine_Native_fileNext(env, job: jlong) -> jstring, std::ptr::null_mut(), {
    match handle::<Job>(job)?.transcription.next() {
        Some(words) => {
            let mut json = String::new();
            json_words(&words, &mut json);
            jstr(env, &json)
        }
        None => Ok(std::ptr::null_mut()),
    }
});

jni_fn!(fn Java_uz_gapir_engine_Native_filePosition(_env, job: jlong) -> jni::sys::jfloat, 0.0, {
    Ok(handle::<Job>(job)?.transcription.position())
});

jni_fn!(fn Java_uz_gapir_engine_Native_fileFree(_env, job: jlong) -> (), (), {
    release::<Job>(job);
    Ok(())
});

jni_fn!(fn Java_uz_gapir_engine_Native_splitPoint(env, path: JString<'l>, start: jlong, count: jlong) -> jlong, -1, {
    let audio = audio::read_wav(&string(env, &path)?, start.max(0) as u64, count.max(0) as u64).map_err(err)?;
    Ok(start + audio::quietest_point(&audio) as jlong)
});

jni_fn!(fn Java_uz_gapir_engine_Native_lidLoad(env, model: JByteArray<'l>) -> jlong, 0, {
    let model = tinylid::Model::from_bytes(&bytes(env, &model)?).map_err(err)?;
    Ok(to_handle(model))
});

jni_fn!(fn Java_uz_gapir_engine_Native_lidFree(_env, lid: jlong) -> (), (), {
    release::<tinylid::Model>(lid);
    Ok(())
});

// Returns {"s": speech seconds, "p": [["ru", 0.93], ...]}, or null under `min_seconds` of speech.
jni_fn!(fn Java_uz_gapir_engine_Native_lidDetect(env, lid: jlong, pcm: JFloatArray<'l>, len: jint, min_seconds: jni::sys::jfloat, max_seconds: jni::sys::jfloat) -> jstring, std::ptr::null_mut(), {
    let model = handle::<tinylid::Model>(lid)?;
    let mut speech = audio::speech_only(&floats(env, &pcm, len)?);
    if (speech.len() as f32) < min_seconds * 16000.0 {
        return Ok(std::ptr::null_mut());
    }
    speech.truncate((max_seconds * 16000.0) as usize);
    let probs = model.predict(&speech, tinylid::Mode::Fast);
    let top: Vec<String> = model
        .top(&probs, 8)
        .into_iter()
        .map(|(code, p)| {
            let mut o = String::from("[");
            json_str(code, &mut o);
            o.push_str(&format!(",{p:.4}]"));
            o
        })
        .collect();
    jstr(env, &format!("{{\"s\":{:.2},\"p\":[{}]}}", speech.len() as f32 / 16000.0, top.join(",")))
});

jni_fn!(fn Java_uz_gapir_engine_Native_resamplerNew(_env, from: jint, to: jint) -> jlong, 0, {
    if from <= 0 || to <= 0 {
        return Err(format!("bad sample rate {from}"));
    }
    Ok(to_handle(audio::Resampler::new(from as u32, to as u32)))
});

jni_fn!(fn Java_uz_gapir_engine_Native_resamplerPush(env, resampler: jlong, pcm: JFloatArray<'l>, len: jint) -> jfloatArray, std::ptr::null_mut(), {
    let pcm = floats(env, &pcm, len)?;
    let out = handle::<audio::Resampler>(resampler)?.push(&pcm);
    jfloats(env, &out)
});

jni_fn!(fn Java_uz_gapir_engine_Native_resamplerFinish(env, resampler: jlong) -> jfloatArray, std::ptr::null_mut(), {
    let out = handle::<audio::Resampler>(resampler)?.finish();
    jfloats(env, &out)
});

jni_fn!(fn Java_uz_gapir_engine_Native_resamplerFree(_env, resampler: jlong) -> (), (), {
    release::<audio::Resampler>(resampler);
    Ok(())
});
