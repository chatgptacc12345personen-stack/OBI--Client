#version 150

// 1.21.5: plain uniforms (no uniform blocks yet)
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;

in vec3 Position;

out vec3 vDir;

void main() {
    vDir = Position;
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
}
