const { withAppBuildGradle } = require('expo/config-plugins');

/**
 * Forces CMake to hash long intermediate object file paths so Android NDK
 * Ninja builds do not exceed the Windows 260-character MAX_PATH limit.
 */
module.exports = function withWindowsCmakePathFix(config) {
  return withAppBuildGradle(config, (mod) => {
    if (mod.modResults.language !== 'groovy') {
      return mod;
    }
    if (!mod.modResults.contents.includes('CMAKE_OBJECT_PATH_MAX')) {
      const snippet = [
        '        externalNativeBuild {',
        '            cmake {',
        '                arguments "-DCMAKE_OBJECT_PATH_MAX=80"',
        '            }',
        '        }',
      ].join('\n');
      mod.modResults.contents = mod.modResults.contents.replace(
        'defaultConfig {',
        `defaultConfig {\n${snippet}`
      );
    }
    return mod;
  });
};
