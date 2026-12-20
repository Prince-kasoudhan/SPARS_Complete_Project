from app.placement_model import DATASET_FILE, train_placement_model


if __name__ == "__main__":
    _, model_metadata = train_placement_model()
    print(f"Dataset: {DATASET_FILE}")
    print(f"Training samples: {model_metadata['training_samples']}")
    print(f"Test samples: {model_metadata['test_samples']}")
    print(f"Accuracy: {model_metadata['accuracy']:.1%}")
    print(f"Precision: {model_metadata['precision']:.1%}")
    print(f"Recall: {model_metadata['recall']:.1%}")
    print("Placement model and metadata saved in app/.")
