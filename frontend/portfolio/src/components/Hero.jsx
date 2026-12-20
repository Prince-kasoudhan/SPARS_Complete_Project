import React, { useRef } from 'react';
import { Canvas, useFrame } from '@react-three/fiber';
import { Sphere, MeshDistortMaterial, Float } from '@react-three/drei';

function AnimatedSphere() {
  const sphereRef = useRef();
  useFrame((state) => {
    const t = state.clock.getElapsedTime();
    sphereRef.current.rotation.x = Math.cos(t / 4);
    sphereRef.current.rotation.y = Math.sin(t / 4);
  });
  return (
    <Float speed={2} rotationIntensity={1} floatIntensity={2}>
      <Sphere ref={sphereRef} args={[1, 64, 64]} scale={2}>
        <MeshDistortMaterial
          color="#06b6d4"
          attach="material"
          distort={0.4}
          speed={2}
          roughness={0.2}
          metalness={0.5}
        />
      </Sphere>
    </Float>
  );
}

export function Hero() {
  return (
    <section id="about" className="relative min-h-screen flex items-center justify-center pt-20">
      <div className="absolute inset-0 z-0">
        <Canvas camera={{ position: [0, 0, 5], fov: 45 }}>
          <ambientLight intensity={0.5} />
          <directionalLight position={[10, 10, 5]} intensity={1} />
          <AnimatedSphere />
        </Canvas>
      </div>

      <div className="relative z-10 text-center px-6">
        <h2 className="text-cyan-400 font-mono text-sm tracking-widest mb-4">HELLO, I AM</h2>
        <h1 className="text-5xl md:text-7xl font-bold text-white mb-6 tracking-tight">
          Prince Kumar <span className="text-cyan-400">Kasaudhan</span>
        </h1>
        <p className="text-xl text-gray-300 max-w-2xl mx-auto mb-10 leading-relaxed">
          Java Full Stack Developer | Generative AI Enthusiast | Cybersecurity Learner
        </p>
        <div className="flex justify-center gap-4">
          <a href="#projects" className="px-8 py-3 bg-white text-black font-semibold rounded-lg hover:bg-cyan-400 transition-colors">
            View Projects
          </a>
          <a href="#contact" className="px-8 py-3 border border-white/20 text-white font-semibold rounded-lg hover:bg-white/10 transition-colors">
            Contact Me
          </a>
        </div>
      </div>
    </section>
  );
}
