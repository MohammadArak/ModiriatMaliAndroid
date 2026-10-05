"""Read-only KVM availability evidence; this never grants device acceptance.

KVM_GET_API_VERSION: https://www.kernel.org/doc/html/latest/virt/kvm/api.html
Linux x86_64 UAPI request: _IO(0xAE, 0x00) == 0xAE00.
No sudo, module loading, device creation, group changes or VM creation.
"""
import argparse
import errno
import json
import os
import platform
import stat
from pathlib import Path


def query_api(device):
    import fcntl
    descriptor = os.open(device, os.O_RDWR | os.O_CLOEXEC)
    try:
        return fcntl.ioctl(descriptor, 0xAE00, 0)
    finally:
        os.close(descriptor)


def probe_device(device=Path('/dev/kvm')):
    result = dict(kvmUsable=False, status='missing_device', apiVersion=None)
    try:
        metadata = device.stat()
    except FileNotFoundError:
        return result
    except OSError as error:
        return dict(result, status='device_stat_failed', errno=error.errno)
    result.update(deviceMode=oct(stat.S_IMODE(metadata.st_mode)), deviceGroupId=metadata.st_gid)
    if not stat.S_ISCHR(metadata.st_mode):
        return dict(result, status='not_character_device')
    try:
        result['apiVersion'] = query_api(device)
    except OSError as error:
        status = 'permission_denied' if error.errno in (errno.EACCES, errno.EPERM) else 'kvm_api_failed'
        return dict(result, status=status, errno=error.errno)
    return dict(result, kvmUsable=result['apiVersion'] == 12,
                status='api_available' if result['apiVersion'] == 12 else 'unsupported_api')


def collect():
    system, machine = platform.system(), platform.machine()
    if system == 'Linux' and machine == 'x86_64':
        result = probe_device()
    else:
        result = dict(kvmUsable=False, status='unsupported_platform', apiVersion=None)
    # Export boolean capability hints only, not cpuinfo, usernames, hostnames or environment.
    cpu_virtualization = None
    if system == 'Linux':
        try:
            cpu_virtualization = any(flag in Path('/proc/cpuinfo').read_text().split() for flag in ('vmx', 'svm'))
        except OSError:
            pass
    result.update(system=system, machine=machine, cpuVirtualizationFlagExposed=cpu_virtualization,
                  kvmModulePresent=Path('/sys/module/kvm').is_dir() if system == 'Linux' else None,
                  deviceAcceptance=False, nativeTestsExecuted=0)
    return result


def main(argv=None):
    parser = argparse.ArgumentParser()
    parser.add_argument('--output', type=Path, required=True)
    parser.add_argument('--require', action='store_true')
    args = parser.parse_args(argv)
    result = collect()
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(json.dumps(result, indent=2) + '\n', encoding='utf-8')
    print(f"KVM diagnostic: {result['status']}; device acceptance remains unverified.")
    if args.require and not result['kvmUsable']:
        print('::error::Required native tests cannot run: KVM API is unavailable. Inspect kvm-diagnostics.json.')
        return 1
    return 0


if __name__ == '__main__':
    raise SystemExit(main())
