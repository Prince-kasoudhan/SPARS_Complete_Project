import React, { useState, useEffect } from 'react';
import { motion, AnimatePresence } from 'framer-motion';

export function Loader({ onComplete }) {
  const [progress, setProgress] = useState(0);
  const [skipped, setSkipped] = useState(false);

  useEffect(() => {
    const timer = setInterval(() => {
      setProgress((prev) => {
        if (prev >= 100) {
          clearInterval(timer);
          setTimeout(onComplete, 400);
          return 100;
        }
        return prev + 10;
      });
    }, 120);
    return () => clearInterval(timer);
  }, [onComplete]);

  if (skipped) return null;

  return (
    <AnimatePresence>
      <motion.div
        initial={{ opacity: 1 }}
        exit={{ opacity: 0 }}
        className="fixed inset-0 z-50 bg-black text-cyan-400 font-mono flex flex-col items-center justify-center p-6 select-none"
      >
        <div className="max-w-md w-full border border-cyan-500/30 bg-black/80 p-8 rounded-xl shadow-[0_0_30px_rgba(6,182,212,0.15)] backdrop-blur-md">
          <div className="text-xs tracking-widest text-cyan-500/60 mb-2">SYSTEM BOOT SEQUENCE</div>
          <h1 className="text-2xl font-bold tracking-wider text-white mb-4">PRINCE.OS</h1>
          <p className="text-sm text-cyan-300 mb-6">INITIALIZING DEVELOPER ENVIRONMENT...</p>

          <div className="w-full bg-cyan-950/50 h-2 rounded-full overflow-hidden mb-6 border border-cyan-500/20">
            <motion.div
              className="bg-gradient-to-r from-cyan-500 to-purple-500 h-full"
              style={{ width: `${progress}%` }}
            />
          </div>

          <div className="flex justify-between items-center text-xs text-cyan-400/80">
            <span>SECURE KERNEL v5.5</span>
            <span>{progress}%</span>
          </div>

          <button
            onClick={() => {
              setSkipped(true);
              onComplete();
            }}
            className="mt-8 w-full py-2.5 text-xs tracking-widest uppercase border border-cyan-500/40 hover:bg-cyan-500/10 text-cyan-300 transition-all rounded"
          >
            Skip Intro [ESC]
          </button>
        </div>
      </motion.div>
    </AnimatePresence>
  );
}
