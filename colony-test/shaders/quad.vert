#version 120
attribute vec4 a_position;
attribute vec4 a_color;
attribute vec2 a_texCoord0;
uniform mat4 u_projTrans;
varying vec4 v_color;
varying vec2 v_uv;
varying vec2 v_pos;
void main() {
    v_color = a_color;
    v_uv = a_texCoord0;
    v_pos = a_position.xy;
    gl_Position = u_projTrans * a_position;
}
