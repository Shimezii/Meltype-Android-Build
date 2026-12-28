"""Opt-in use of upstream's production dictionary asset pipeline for testable debug builds."""
from pathlib import Path
from patch_utils import replace


def apply(gradle: Path):
    # Specifically target the dictionary transform, not the separate release-only
    # native library rules. The debug build remains debuggable for the device tests.
    old = """    onVariants(selector().all()) { variant ->
        if (variant.buildType in ['release', 'releaseUnsigned']) {"""
    new = """    onVariants(selector().all()) { variant ->
        if (variant.buildType in ['release', 'releaseUnsigned'] ||
            (variant.buildType == 'debug' && project.hasProperty('labCompactAssets'))) {"""
    replace(gradle, old, new)
