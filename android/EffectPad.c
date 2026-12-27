// Android's uinput command acknowledges FF uploads without reporting their contents.
// Read the uploaded strengths and duration on our own gamepad descriptor instead.
#include <errno.h>
#include <fcntl.h>
#include <jni.h>
#include <linux/uinput.h>
#include <string.h>
#include <sys/ioctl.h>
#include <unistd.h>

#define JNI_METHOD(name) Java_dev_joycon2_driver_EffectPad_##name

static int configure(JNIEnv *env, int fd, jintArray codes, int axes) {
    jsize count = (*env)->GetArrayLength(env, codes);
    for (jsize i = 0; i < count; i++) {
        jint code;
        (*env)->GetIntArrayRegion(env, codes, i, 1, &code);
        if (!axes) {
            if (ioctl(fd, UI_SET_KEYBIT, code) < 0) return -1;
            continue;
        }
        int limit = code >= ABS_HAT0X ? 1 : 2047;
        struct uinput_abs_setup axis = {.code = code, .absinfo = {
            .minimum = -limit, .maximum = limit
        }};
        if (ioctl(fd, UI_SET_ABSBIT, code) < 0 || ioctl(fd, UI_ABS_SETUP, &axis) < 0) return -1;
    }
    return 0;
}

JNIEXPORT jint JNICALL JNI_METHOD(create)(JNIEnv *env, jclass type, jstring label,
        jint vendor, jint product, jintArray keys, jintArray axes, jint effects) {
    (void)type;
    int fd = open("/dev/uinput", O_RDWR | O_NONBLOCK | O_CLOEXEC);
    if (fd < 0) return -1;
    struct uinput_setup pad = {.id = {BUS_BLUETOOTH, vendor, product, 1}, .ff_effects_max = effects};
    const char *name = (*env)->GetStringUTFChars(env, label, NULL);
    if (!name) { close(fd); return -1; }
    strlcpy(pad.name, name, sizeof(pad.name));
    (*env)->ReleaseStringUTFChars(env, label, name);
    if (ioctl(fd, UI_SET_EVBIT, EV_KEY) < 0 || ioctl(fd, UI_SET_EVBIT, EV_ABS) < 0 ||
        ioctl(fd, UI_SET_EVBIT, EV_FF) < 0 || ioctl(fd, UI_SET_FFBIT, FF_RUMBLE) < 0 ||
        configure(env, fd, keys, 0) < 0 || configure(env, fd, axes, 1) < 0 ||
        ioctl(fd, UI_DEV_SETUP, &pad) < 0 || ioctl(fd, UI_DEV_CREATE) < 0) {
        close(fd);
        return -1;
    }
    return fd;
}

// Event layout shared with Effects.accept: kind, slot, strong/count, weak, delay, duration.
JNIEXPORT jint JNICALL JNI_METHOD(receive)(JNIEnv *env, jclass type, jint fd, jintArray values) {
    (void)type;
    struct input_event e;
    ssize_t bytes = read(fd, &e, sizeof(e));
    if (bytes < 0 && (errno == EAGAIN || errno == EINTR)) return 0;
    if (bytes != sizeof(e)) return -1;
    jint event[6] = {0};
    if (e.type == EV_UINPUT && e.code == UI_FF_UPLOAD) {
        struct uinput_ff_upload upload = {.request_id = e.value};
        if (ioctl(fd, UI_BEGIN_FF_UPLOAD, &upload) < 0) return 0;
        const struct ff_effect *effect = &upload.effect;
        if (effect->type == FF_RUMBLE) {
            event[0] = 1;
            event[1] = effect->id;
            event[2] = effect->u.rumble.strong_magnitude;
            event[3] = effect->u.rumble.weak_magnitude;
            event[4] = effect->replay.delay;
            event[5] = effect->replay.length;
        } else {
            upload.retval = -EINVAL;
        }
        if (ioctl(fd, UI_END_FF_UPLOAD, &upload) < 0) return 0;
    } else if (e.type == EV_FF) {
        event[0] = 2;
        event[1] = e.code;
        event[2] = e.value;
    } else if (e.type == EV_UINPUT && e.code == UI_FF_ERASE) {
        struct uinput_ff_erase erase = {.request_id = e.value};
        if (ioctl(fd, UI_BEGIN_FF_ERASE, &erase) < 0) return 0;
        event[0] = 3;
        event[1] = erase.effect_id;
        if (ioctl(fd, UI_END_FF_ERASE, &erase) < 0) return 0;
    } else {
        return 0;
    }
    (*env)->SetIntArrayRegion(env, values, 0, 6, event);
    return 1;
}
